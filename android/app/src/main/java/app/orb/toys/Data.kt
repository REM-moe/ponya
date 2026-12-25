package app.orb.toys

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Looper
import android.os.StatFs
import android.provider.CalendarContract.Instances
import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** What a widget can show next to its object. Each source gives a big line and a small line. */
object Data {
    val SOURCES = listOf(
        "none" to "Nothing", "time" to "Time", "date" to "Date", "day" to "Day", "battery" to "Battery", "weather" to "Weather",
        "event" to "Next event", "alarm" to "Alarm", "steps" to "Steps", "countdown" to "Countdown", "year" to "Year", "storage" to "Storage", "note" to "My text",
    )

    /** The permission a source needs before it can show real values, or null. */
    fun permission(source: String): String? = when (source) {
        "event" -> Manifest.permission.READ_CALENDAR
        "weather" -> Manifest.permission.ACCESS_COARSE_LOCATION
        "steps" -> if (Build.VERSION.SDK_INT >= 29) Manifest.permission.ACTIVITY_RECOGNITION else null
        else -> null
    }

    private fun allowed(ctx: Context, source: String) = permission(source)?.let { ctx.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED } ?: true
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("orb_data", Context.MODE_PRIVATE)

    /** Fixed words as a date pattern: quoted, so a TextClock shows them as they are. */
    private fun q(words: String) = "'" + words.ifEmpty { " " }.replace("'", "''") + "'"

    /**
     * Date patterns for the big and small lines. Time and date stay live patterns, so the
     * home-screen TextClock keeps them current by itself; everything else is fixed words.
     */
    fun formats(ctx: Context, d: Design): Pair<String, String> = runCatching {
        when (d.text) {
            "time" -> "HH:mm" to "EEE, d MMM"
            "date" -> "d" to "EEEE"
            "day" -> "EEE" to "d MMMM"
            "battery" -> q("${ctx.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%") to q("Battery")
            "weather" -> weather(ctx)
            "event" -> event(ctx)
            "alarm" -> ctx.getSystemService(AlarmManager::class.java).nextAlarmClock
                ?.let { q(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.triggerTime))) to q("Next alarm") } ?: (q("Off") to q("No alarm set"))
            "steps" -> steps(ctx)
            "countdown" -> if (d.day == 0L) q("0") to q("Pick a date") else (d.day - LocalDate.now().toEpochDay()).let {
                q(abs(it).toString()) to q((if (it >= 0) "days to " else "days since ") + d.note.ifBlank { "the day" })
            }
            "year" -> LocalDate.now().let { q("${it.dayOfYear * 100 / it.lengthOfYear()}%") to q("of ${it.year}") }
            "storage" -> q("${StatFs(Environment.getDataDirectory().path).availableBytes / 1_000_000_000} GB") to q("free")
            "note" -> q(d.note.ifBlank { "Your text" }) to q("")
            else -> q("") to q("")
        }
    }.getOrElse { Log.w("orb", "data ${d.text}", it); q("--") to q("") }

    private fun event(ctx: Context): Pair<String, String> {
        if (!allowed(ctx, "event")) return q("Calendar") to q("Allow it in the app")
        val now = System.currentTimeMillis()
        val week = Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, now); ContentUris.appendId(it, now + 7 * 86_400_000L) }.build()
        ctx.contentResolver.query(week, arrayOf(Instances.TITLE, Instances.BEGIN), "${Instances.ALL_DAY} = 0", null, "${Instances.BEGIN} ASC")?.use {
            if (it.moveToFirst()) return q((it.getString(0) ?: "Event").take(16)) to q(SimpleDateFormat("EEE HH:mm", Locale.getDefault()).format(Date(it.getLong(1))))
        }
        return q("Free") to q("Nothing this week")
    }

    private var counting = false

    /** Steps today: the phone counts steps since it started, so the first reading of each day is kept as zero. */
    private fun steps(ctx: Context): Pair<String, String> {
        if (!allowed(ctx, "steps")) return q("Steps") to q("Allow it in the app")
        val p = prefs(ctx)
        if (!counting) {
            val sensors = ctx.getSystemService(SensorManager::class.java)
            val counter = sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return q("0") to q("No step sensor")
            counting = true
            // ponytail: listens for as long as the app is alive; steps taken while it is not are still counted by the phone
            sensors.registerListener(object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) {
                    val total = e.values[0].toLong(); val today = LocalDate.now().toEpochDay()
                    val edit = p.edit()
                    if (p.getLong("step_day", -1) != today || total < p.getLong("step_base", 0)) edit.putLong("step_day", today).putLong("step_base", total)
                    edit.putLong("step_now", total).apply()
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }, counter, SensorManager.SENSOR_DELAY_NORMAL)
        }
        return q("%,d".format(max(0L, p.getLong("step_now", 0) - p.getLong("step_base", 0)))) to q("steps today")
    }

    @Volatile private var fetching = false

    /** Temperature here and now, from open-meteo.com (free, no key). Refetched at most every 30 minutes. */
    @SuppressLint("MissingPermission")
    private fun weather(ctx: Context): Pair<String, String> {
        if (!allowed(ctx, "weather")) return q("--°") to q("Allow location in the app")
        val p = prefs(ctx)
        val now = System.currentTimeMillis()
        if (now - p.getLong("wx_at", 0) > 30 * 60_000L && !fetching) {
            fetching = true
            thread {
                try {
                    val here = locate(ctx)
                    if (here == null) p.edit().putLong("wx_at", now - 29 * 60_000L).putString("wx_w", "Finding you…").apply()      // look again in a minute
                    else {
                        // two decimals is about a kilometre: enough for weather, not an address
                        val url = "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&current=temperature_2m,weather_code".format(Locale.US, here.first, here.second)
                        val link = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 8000; readTimeout = 8000 }
                        val current = JSONObject(link.inputStream.bufferedReader().use { it.readText() }).getJSONObject("current")
                        p.edit().putLong("wx_at", now).putString("wx_t", "${current.getDouble("temperature_2m").roundToInt()}°").putString("wx_w", sky(current.getInt("weather_code"))).apply()
                        Live.refresh(ctx)
                    }
                } catch (e: Exception) { Log.w("orb", "weather", e) } finally { fetching = false }
            }
        }
        return q(p.getString("wx_t", "--°")!!) to q(p.getString("wx_w", "Weather")!!)
    }

    /**
     * Latitude and longitude. The phone often has no remembered position, so this asks for a fresh one
     * and waits up to ten seconds. Android only answers while the app is open or a widget is moving,
     * so the last answer is kept and reused when the widget refreshes in the background.
     */
    @SuppressLint("MissingPermission")
    private fun locate(ctx: Context): Pair<Double, Double>? {
        val p = prefs(ctx)
        val places = ctx.getSystemService(LocationManager::class.java)
        val on = places.getProviders(true)
        var fix = on.mapNotNull { runCatching { places.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        if (fix == null) runCatching {
            // ask every source at once (network, GPS, fused); the first real answer wins
            val wait = CountDownLatch(1)
            for (provider in on) {
                if (provider == LocationManager.PASSIVE_PROVIDER) continue
                if (Build.VERSION.SDK_INT >= 30) places.getCurrentLocation(provider, null, ctx.mainExecutor) { if (it != null) { fix = it; wait.countDown() } }
                else @Suppress("DEPRECATION") places.requestSingleUpdate(provider, { fix = it; wait.countDown() }, Looper.getMainLooper())
            }
            wait.await(12, TimeUnit.SECONDS)
        }
        fix?.let { p.edit().putFloat("lat", it.latitude.toFloat()).putFloat("lon", it.longitude.toFloat()).apply() }
        return if (p.contains("lat")) p.getFloat("lat", 0f).toDouble() to p.getFloat("lon", 0f).toDouble() else null
    }

    private fun sky(code: Int) = when (code) {
        0 -> "Clear"; 1, 2 -> "Partly cloudy"; 3 -> "Cloudy"; 45, 48 -> "Fog"
        in 51..67 -> "Rain"; in 71..77 -> "Snow"; in 80..82 -> "Showers"; in 85..86 -> "Snow"; else -> if (code >= 95) "Storm" else "Weather"
    }
}
