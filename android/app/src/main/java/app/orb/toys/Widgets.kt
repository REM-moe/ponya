package app.orb.toys

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import kotlin.math.max
import kotlin.math.min

/** A home-screen widget. It is only a picture and two text lines; [Live] makes the pictures. */
open class OrbWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { Live.show(context, it) }
        Live.sync(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = Live.show(context, id)

    override fun onDeleted(context: Context, ids: IntArray) = ids.forEach { Store.unbind(context, it) }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Live.POKE) {
            // Drawing happens on the engine thread after this returns. Without holding the broadcast open, a phone that is strict
            // about background apps puts Ponya back to sleep first, and a widget dropped from the launcher's list stays empty.
            val held = goAsync()
            super.onReceive(context, intent)
            Studio.post { held.finish() }       // queued behind the drawing that onUpdate just asked for
            return
        }
        // keep the app awake while the object moves; Android allows a tap-started receiver about 10 s
        val pending = goAsync()
        Live.poke(context, intent.getIntExtra("id", 0)) { pending.finish() }
    }
}

class Widget2x2 : OrbWidget()
class Widget4x2 : OrbWidget()
class Widget4x4 : OrbWidget()

/** Streams pictures into the widgets: once when something changes, many times a second while they move. */
object Live {
    const val POKE = "app.orb.toys.POKE"
    private const val BURST_MS = 8000L
    private const val MAX_PX = 1080f           // longest side of a resting picture
    private const val MOVING_PX = 480f         // and of one sent while the object moves: half the bytes, and the eye cannot tell in motion
    private val PROVIDERS = mapOf("2x2" to Widget2x2::class.java, "4x2" to Widget4x2::class.java, "4x4" to Widget4x4::class.java)
    private val BIG = intArrayOf(R.id.big_a, R.id.big_b, R.id.big_c, R.id.big_d)
    private val SUB = intArrayOf(R.id.sub_a, R.id.sub_b, R.id.sub_c, R.id.sub_d)
    private val FONTS = listOf("sans", "round", "serif", "mono")

    /** True while [LiveService] runs, which is what lets "Always" widgets keep moving. */
    @Volatile var always = false
    /** True while the app is on screen: the widgets are hidden behind it, so drawing them would be wasted work. */
    @Volatile var front = false
    private val bursts = HashMap<Int, Long>()       // widget id -> when its tap burst ends; engine thread only
    private val starts = HashMap<Int, Long>()       // widget id -> when its tap burst began
    private var looping = false
    private var rounds = 0L; private var busy = 0L; private var logged = 0L; private var due = 0L; private var late = 0L

    fun ids(ctx: Context): List<Int> {
        val manager = AppWidgetManager.getInstance(ctx)
        return PROVIDERS.values.flatMap { manager.getAppWidgetIds(ComponentName(ctx, it)).toList() }
    }

    fun show(ctx: Context, id: Int) { val app = ctx.applicationContext; Studio.post { push(app, id, -1f, true) } }

    /** Redraw every widget after a design changed. */
    fun refresh(ctx: Context) {
        val app = ctx.applicationContext
        Studio.post { ids(app).forEach { push(app, it, -1f, true) }; loop(app) }
        sync(app)
    }

    /** Asks the launcher to place a widget showing [d]. The user confirms in the system dialog. */
    fun pin(ctx: Context, d: Design): Boolean {
        val manager = AppWidgetManager.getInstance(ctx)
        if (!manager.isRequestPinAppWidgetSupported) return false
        Store.pending(ctx, d.id)
        val app = ctx.applicationContext
        Studio.post {
            // the launcher's "Add to Home screen?" box shows this picture; without it Samsung shows a grey box
            val preview = RemoteViews(app.packageName, R.layout.widget)
            preview.setImageViewBitmap(R.id.img, Studio.frame(app, d, d.cols * 110, d.rows * 110, -1f, true))
            preview.setViewVisibility(R.id.txt, View.GONE)
            val extras = Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, preview) }
            manager.requestPinAppWidget(ComponentName(app, PROVIDERS.getValue(d.size)), extras, null)
        }
        return true
    }

    /** Starts or stops the service that keeps "Always" widgets moving. */
    fun sync(ctx: Context) {
        val app = ctx.applicationContext
        val wanted = ids(app).any { id -> Store.bound(app, id)?.let { it.motion != "none" && it.play == "always" } == true }
        val service = Intent(app, LiveService::class.java)
        if (!wanted) { app.stopService(service); return }
        // Android refuses this when the app is in the background (after a reboot, say); the widget then moves on tap until the app is opened
        try { app.startForegroundService(service) } catch (e: Exception) { Log.w("orb", "cannot keep widgets moving yet: ${e.message}") }
    }

    fun poke(ctx: Context, id: Int, done: () -> Unit) {
        val app = ctx.applicationContext
        Studio.post {
            // a tap plays the moves once from the start: one whole loop of a sequence, at most 8 s
            val d = Store.bound(app, id)
            val ms = if (d == null) 0L else (Studio.loopSeconds(app, d) / d.speed * 1000).toLong().coerceIn(2000L, BURST_MS)
            val now = SystemClock.uptimeMillis()
            starts[id] = now
            bursts[id] = now + ms
            Studio.handler.postDelayed(done, ms + 400)
            loop(app)
        }
    }

    fun loop(app: Context) {
        if (looping) return
        looping = true
        tick(app)
    }

    private fun tick(app: Context) {
        val now = SystemClock.uptimeMillis()
        if (due > 0) late += now - due
        val awake = app.getSystemService(PowerManager::class.java).isInteractive
        var moving = false
        try {
            for (id in ids(app)) {
                val d = Store.bound(app, id) ?: continue
                if (d.motion == "none") continue
                val burst = (bursts[id] ?: 0L) > now
                if (burst || (always && d.play == "always")) {
                    moving = true
                    if (awake && !front) push(app, id, if (burst) (now - (starts[id] ?: now)) / 1000f else Studio.clock(), false)
                } else if (bursts.remove(id) != null) push(app, id, -1f, false)      // settle back to rest
            }
        } catch (e: Throwable) { Log.e("orb", "tick", e) }
        // about 30 pictures a second; nothing is drawn while the screen is off
        // and nothing while the app itself covers the home screen. A round that took long is followed by an equal rest,
        // so many widgets on a slow phone move a little less often instead of starving everything else.
        val spent = SystemClock.uptimeMillis() - now
        // one line every 5 s while widgets move: rounds a second and the cost of one round (adb logcat -s orb)
        rounds++; busy += spent
        if (now - logged >= 5000) { Log.d("orb", "rounds/s=${rounds * 1000 / max(1L, now - logged)} ms/round=${busy / rounds} late=${late / rounds}"); rounds = 0; busy = 0; late = 0; logged = now }
        val wait = if (awake && !front) max(33L - spent, spent / 3) else 1000L
        due = SystemClock.uptimeMillis() + wait
        if (moving) Studio.handler.postDelayed({ tick(app) }, wait) else { looping = false; due = 0 }
    }

    private fun push(app: Context, id: Int, t: Float, full: Boolean) {
        val d = Store.bound(app, id) ?: return
        val manager = AppWidgetManager.getInstance(app)
        val options = manager.getAppWidgetOptions(id)
        var wdp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        var hdp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        if (wdp <= 0 || hdp <= 0) { wdp = d.cols * 80; hdp = d.rows * 80 }
        val density = app.resources.displayMetrics.density
        val w = wdp * density; val h = hdp * density
        val k = min(1f, (if (t < 0) MAX_PX else MOVING_PX) / max(w, h))
        val views = RemoteViews(app.packageName, R.layout.widget)
        views.setImageViewBitmap(R.id.img, Studio.frame(app, d, (w * k).toInt(), (h * k).toInt(), t, false, sharp = t < 0))
        if (!full) return manager.partiallyUpdateAppWidget(id, views)

        val cell = Scene.poster(d, w, h)
        val font = FONTS.indexOf(d.font).coerceAtLeast(0)
        val (f1, f2) = Data.formats(app, d)
        for (i in BIG.indices) {
            val on = d.text != "none" && i == font
            views.setViewVisibility(BIG[i], if (on) View.VISIBLE else View.GONE)
            views.setViewVisibility(SUB[i], if (on) View.VISIBLE else View.GONE)
            if (!on) continue
            for ((view, format) in listOf(BIG[i] to f1, SUB[i] to f2)) {
                views.setCharSequence(view, "setFormat12Hour", format)
                views.setCharSequence(view, "setFormat24Hour", format)
            }
            views.setTextColor(BIG[i], d.ink)
            views.setTextColor(SUB[i], Color.argb(204, Color.red(d.ink), Color.green(d.ink), Color.blue(d.ink)))
            views.setTextViewTextSize(BIG[i], TypedValue.COMPLEX_UNIT_PX, Scene.bigSize(d, cell))
            views.setTextViewTextSize(SUB[i], TypedValue.COMPLEX_UNIT_PX, Scene.subSize(d, cell))
        }
        // the text sits inside the fitted design, which is centred in whatever box the launcher gave
        val pw = cell * d.cols; val ph = cell * d.rows
        val (tx, ty) = Scene.textAt(d, pw, ph)
        views.setViewPadding(R.id.txt, ((w - pw) / 2 + tx).toInt().coerceAtLeast(0), ((h - ph) / 2 + ty).toInt().coerceAtLeast(0), 0, 0)

        // a tap plays the motion; a widget that has none opens the app
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val tap = if (d.motion == "none") {
            PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), flags)
        } else {
            val provider = manager.getAppWidgetInfo(id)?.provider ?: ComponentName(app, PROVIDERS.getValue(d.size))
            PendingIntent.getBroadcast(app, 0, Intent(POKE).setComponent(provider).setData(Uri.parse("orb://poke/$id")).putExtra("id", id), flags)
        }
        views.setOnClickPendingIntent(R.id.root, tap)
        manager.updateAppWidget(id, views)
    }
}

/** After a restart or an app update the widgets are drawn again and "Always" widgets start moving again. */
class Boot : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Live.refresh(context)
}

/** Keeps the app alive so widgets set to play "Always" can keep moving. */
class LiveService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("live", "Moving widgets", NotificationManager.IMPORTANCE_MIN))
        val note = Notification.Builder(this, "live").setSmallIcon(R.drawable.ic_orb).setContentTitle("Your widgets are moving").build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1, note)
        Live.always = true
        val app = applicationContext
        Studio.post { Live.loop(app) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onDestroy() {
        Live.always = false
        super.onDestroy()
    }
}
