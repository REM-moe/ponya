package app.orb.toys

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The one thread that owns the 3D engine. The app preview and the home-screen widgets
 * both ask it for finished pictures, so what you design is exactly what you get.
 */
object Studio {
    private val thread = HandlerThread("orb").apply { start() }
    val handler = Handler(thread.looper)
    private var renderer: Renderer? = null
    private const val SHARP = 960        // side of the object's picture when it rests on a big widget
    private const val QUICK = 480        // and while it turns, or on a small one
    private val models = HashMap<String, Renderer.Model>()
    // finished pictures of objects that are standing still, newest kept; engine thread only. 6 sharp ones are about 22 MB.
    private val sprites = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?) = size > 6
    }

    fun post(work: () -> Unit) {
        handler.post { try { work() } catch (e: Throwable) { Log.e("orb", "studio", e) } }
    }

    /** Runs [work] on the engine thread and returns its result. */
    suspend fun <T> on(work: () -> T): T = suspendCancellableCoroutine { c -> handler.post { c.resumeWith(runCatching(work)) } }

    /** Seconds on a clock shared by every preview and widget, so their motion stays in step. */
    fun clock() = (SystemClock.uptimeMillis() % 3_600_000L) / 1000f

    private fun renderer(ctx: Context) = renderer
        ?: Renderer(SHARP, runCatching { ctx.assets.open("studio_ibl.ktx").use { it.readBytes() } }.getOrNull()).also { renderer = it }

    /** A built-in model by name, or an imported file by path. Falls back to the potion when it will not load. */
    private fun model(ctx: Context, key: String): Renderer.Model {
        models[key]?.let { return it }
        val bytes = runCatching {
            if (key.startsWith("/")) File(key).readBytes() else ctx.assets.open("$key.glb").use { it.readBytes() }
        }.getOrNull()
        val began = SystemClock.uptimeMillis()
        val model = bytes?.let { renderer(ctx).load(it) }
        Log.d("orb", "loaded $key in ${SystemClock.uptimeMillis() - began} ms")
        if (model == null) {
            check(key != "potion") { "the built-in potion is missing" }
            Log.w("orb", "could not load $key, using the potion")
            return model(ctx, "potion")
        }
        models[key] = model
        return model
    }

    fun clips(ctx: Context, key: String): List<String> = model(ctx, key).clips

    /** The object alone, for pickers and lists. */
    fun thumb(ctx: Context, key: String): Bitmap =
        renderer(ctx).render(model(ctx, key), 0f, 35f, 0f, -1, 0f, QUICK).copy(Bitmap.Config.ARGB_8888, false)

    /** One finished picture of the widget. [t] is seconds of motion, or negative for the resting pose. */
    /** [sharp]: draw the object at full detail. Only for a picture that will sit still on the home screen: it is four times the work. */
    fun frame(ctx: Context, d: Design, w: Int, h: Int, t: Float, text: Boolean, sharp: Boolean = false): Bitmap {
        val bare = d.model == "none"             // a widget of words only
        val m = model(ctx, if (bare) "potion" else d.model)      // ponytail: a stand-in model keeps the timing code on one path
        val (_, move, time) = at(ctx, d, if (t < 0) -1f else t * d.speed)
        var pitch = 0f; var yaw = d.yaw; var roll = 0f
        // inside a sequence a turn is one whole turn, so the object ends where the next move picks it up
        val whole = if (d.steps.size > 1) 360f * time / 3f else null
        val parts = move.split("+")         // one step can hold several moves that play together
        if (time >= 0) for (part in parts) when (part) {
            "spin" -> yaw += whole ?: (50f * time)
            "tumble" -> if (whole != null) { pitch += whole; yaw += whole } else { pitch += 47f * time; yaw += 83f * time; roll += 29f * time }
        }
        val name = parts.firstOrNull { it.startsWith("clip:") }
        val clip = if (name != null && m.clips.isNotEmpty()) m.clips.indexOf(name.drop(5)).coerceAtLeast(0) else -1
        // Float, rock, jump, fall and revolve only slide the finished picture of the object around, so the 3D engine
        // is not needed again until the object itself turns or plays its own animation. That picture is kept.
        val still = clip < 0 && (time < 0 || parts.none { it == "spin" || it == "tumble" })
        // the editor redraws on every nudge of a slider, so it keeps the quick size; a resting home-screen widget gets the sharp one
        val px = if (sharp && maxOf(w, h) > QUICK) SHARP else QUICK
        val sprite = when {
            bare -> Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            still -> sprites.getOrPut("${d.model}|$pitch|$yaw|$roll|$px") { renderer(ctx).render(m, pitch, yaw, roll, clip, 0f, px).copy(Bitmap.Config.ARGB_8888, false) }
            // a turning object is drawn at the size it will appear (in steps of 32 px), so nothing is spent shrinking it afterwards
            else -> renderer(ctx).render(m, pitch, yaw, roll, clip, if (time < 0) 0f else time, ((Scene.drawn(d, w.toFloat(), h.toFloat()).toInt() + 31) / 32 * 32).coerceIn(96, if (sharp) 736 else QUICK))
        }
        val out = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        Scene.draw(Canvas(out), ctx, d, move, sprite, m.ground, if (bare) 0f else m.spread, out.width.toFloat(), out.height.toFloat(), time, text)
        return out
    }

    /** In a sequence each move plays once, for this many seconds, then the next one starts. */
    private fun length(step: String, m: Renderer.Model) = step.split("+").maxOf { one(it, m) }
    private fun one(move: String, m: Renderer.Model) = when {
        move.startsWith("clip:") -> m.durations.getOrNull(m.clips.indexOf(move.drop(5)).coerceAtLeast(0))?.takeIf { it > 0.2f }?.coerceAtMost(6f) ?: 3f
        move == "jump" -> 1.5f
        move == "fall" -> 2.6f
        move == "float" || move == "rock" -> 3.2f
        else -> 3f
    }

    /** Seconds one pass through the design's moves takes at normal speed. A single move has no end, so it gets 8. */
    fun loopSeconds(ctx: Context, d: Design): Float =
        if (d.steps.size == 1) 8f else model(ctx, d.model).let { m -> d.steps.sumOf { length(it, m).toDouble() }.toFloat() }

    /** Where [time] falls in a loop of steps this long: the step's place, and the seconds into it. */
    fun pick(lengths: List<Float>, time: Float): Pair<Int, Float> {
        var rest = time % lengths.sum(); var i = 0
        while (i < lengths.lastIndex && rest >= lengths[i]) rest -= lengths[i++]
        return i to rest
    }
    init { check(pick(listOf(1f, 2f), 4.5f) == (1 to 0.5f)) { "sequence timing is off" } }

    /** The move playing at [time] seconds: its place in the order, its name, and the seconds into it. */
    fun at(ctx: Context, d: Design, time: Float): Triple<Int, String, Float> {
        val steps = d.steps
        if (steps.size == 1 || time < 0) return Triple(0, steps[0], time)
        val m = model(ctx, d.model)
        val (i, rest) = pick(steps.map { length(it, m) }, time)
        return Triple(i, steps[i], rest)
    }
}

/** Lays the widget out: background, shadow, the object where the user put it, and the text. */
object Scene {
    private const val TAU = (2 * PI).toFloat()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val faces = HashMap<String, Typeface>()
    private val keep = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    // painted-once layers, newest kept: a background and a corner mask for each widget size in use
    private val layers = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?) = size > 16
    }
    private fun layer(key: String, w: Float, h: Float, config: Bitmap.Config, paint: (Canvas) -> Unit): Bitmap = synchronized(layers) {
        layers.getOrPut(key) { Bitmap.createBitmap(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1), config).also { paint(Canvas(it)) } }
    }
    // ponytail: background pictures stay in memory until the app is closed; they are at most 1200 px, evict if that ever hurts
    private val photos = HashMap<String, Bitmap?>()
    private fun photo(path: String) = synchronized(photos) { photos.getOrPut(path) { BitmapFactory.decodeFile(path) } }

    /** The size of one grid cell of the design when it is fitted, whole, into a box of this size. */
    fun poster(d: Design, w: Float, h: Float) = min(w / d.cols, h / d.rows)
    init { check(poster(Design(size = "4x2"), 200f, 200f) == 50f) { "a wide design must shrink to fit a square" } }

    /** The part of the widget the object lives in: the left half when a wide widget also has text. */
    private fun box(d: Design, w: Float, h: Float) = if (d.cols > d.rows && d.text != "none") RectF(0f, 0f, w / 2, h) else RectF(0f, 0f, w, h)

    /** The object's size at scale 1, in pixels. Dragging moves it in units of this. */
    fun side(d: Design, w: Float, h: Float) = box(d, w, h).let { min(it.width(), it.height()) }

    /** Text sizes as a share of one grid cell, shared with the widget's TextClocks. Long words get a smaller big line. */
    fun bigSize(d: Design, cell: Float) = cell * (if (d.rows == 4) 0.7f else 0.42f) * if (d.text in LONG) 0.62f else 1f
    fun subSize(d: Design, cell: Float) = cell * if (d.rows == 4) 0.22f else 0.17f
    private val LONG = setOf("event", "note")
    private fun height(d: Design, cell: Float) = bigSize(d, cell) + subSize(d, cell) * 1.4f

    /**
     * Where the text block's top-left corner is, in pixels. The user can drag it anywhere;
     * until they do it sits bottom-left, or in the right half of a wide widget.
     */
    fun textAt(d: Design, w: Float, h: Float): Pair<Float, Float> {
        if (d.tx >= -0.5f) return d.tx * w to d.ty * h
        val cell = h / d.rows
        return if (d.cols > d.rows) w / 2 to (h - height(d, cell)) / 2 else cell * 0.2f to h - cell * 0.2f - height(d, cell)
    }

    /** Roughly the area the text covers, for telling a finger on the text from a finger on the object. */
    fun textBox(d: Design, w: Float, h: Float): RectF {
        val cell = h / d.rows
        val (x, y) = textAt(d, w, h)
        return RectF(x, y, x + bigSize(d, cell) * 3.2f, y + height(d, cell))
    }

    /** A paint in the design's typeface. Sans and Round are one variable font with different settings. */
    private fun ink(ctx: Context, d: Design, bold: Boolean) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = d.ink
        typeface = faces.getOrPut("${d.font}$bold") {
            when (d.font) {
                "serif" -> Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
                "mono" -> Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
                else -> ctx.resources.getFont(R.font.google_sans_flex)
            }
        }
        if (d.font == "sans" || d.font == "round") fontVariationSettings = "'wght' ${if (bold) 700 else 600}" + if (d.font == "round") ", 'ROND' 100" else ""
    }

    /** How many pixels across the object is drawn in a picture of this size. */
    fun drawn(d: Design, fw: Float, fh: Float): Float {
        val cell = poster(d, fw, fh)
        return box(d, cell * d.cols, cell * d.rows).let { min(it.width(), it.height()) } * d.scale
    }

    fun draw(c: Canvas, ctx: Context, d: Design, move: String, sprite: Bitmap, ground: Float, spread: Float, fw: Float, fh: Float, t: Float, text: Boolean) {
        // The design is a poster: resized on the home screen, its background fills the new box
        // and the object and text keep their proportions in the middle, so nothing is ever cut off.
        val cell = poster(d, fw, fh)
        val r = d.radius / 85f * cell          // a cell is about 85 dp on a phone
        val shape = Path().apply { addRoundRect(RectF(0f, 0f, fw, fh), r, r, Path.Direction.CW) }
        val w = cell * d.cols; val h = cell * d.rows
        val ox = (fw - w) / 2; val oy = (fh - h) / 2
        val b = box(d, w, h)
        val s0 = min(b.width(), b.height())
        val s = s0 * d.scale
        val cx = b.centerX() + d.x * s0
        val cy = b.centerY() + d.y * s0

        // Everything that does not move (the background, and the soft light behind the object) is painted once and kept.
        // A moving widget then costs one copy of that picture per frame instead of repainting it 30 times a second.
        val back = layer("back|$fw|$fh|${d.bg}|${d.c1}|${d.c2}|${d.image}|$r|${d.cols}x${d.rows}|$cx|$cy|$s|${d.model == "none"}", fw, fh, Bitmap.Config.ARGB_8888) { bc ->
            val w = fw; val h = fh
            bc.clipPath(shape)
            fill.shader = null
            fill.style = Paint.Style.FILL
            when (d.bg) {
                "solid" -> { fill.color = d.c1; bc.drawPaint(fill) }
                "gradient" -> { fill.color = Color.WHITE; fill.shader = LinearGradient(0f, 0f, w, h, d.c1, d.c2, Shader.TileMode.CLAMP); bc.drawPaint(fill) }
                "glass" -> { fill.color = Color.argb(56, 255, 255, 255); bc.drawPaint(fill) }
                "photo" -> photo(d.image)?.let { p ->          // the user's picture, cropped to fill
                    val k = maxOf(w / p.width, h / p.height)
                    bc.drawBitmap(p, null, RectF((w - p.width * k) / 2, (h - p.height * k) / 2, (w + p.width * k) / 2, (h + p.height * k) / 2), smooth)
                }
                "stars" -> {
                    fill.color = Color.WHITE; fill.shader = LinearGradient(0f, 0f, w, h, d.c1, d.c2, Shader.TileMode.CLAMP); bc.drawPaint(fill)
                    fill.shader = null
                    val rnd = java.util.Random(7)                      // the same sky every frame
                    repeat(d.cols * d.rows * 14) {
                        fill.color = Color.argb(70 + rnd.nextInt(186), 255, 255, 255)
                        bc.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h, cell * (0.004f + 0.01f * rnd.nextFloat()), fill)
                    }
                }
            }
            if ((d.bg == "gradient" || d.bg == "stars") && d.model != "none") {          // a soft light behind the object lifts it off the background
                fill.shader = RadialGradient(ox + cx, oy + cy, s * 0.75f, Color.argb(70, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                bc.drawCircle(ox + cx, oy + cy, s * 0.75f, fill)
                fill.shader = null
            }
        }
        c.drawBitmap(back, 0f, 0f, null)
        c.save()
        c.translate(ox, oy)
        var dx = 0f; var dy = 0f; var tilt = 0f; var sx = 1f; var sy = 1f
        fun arc(u: Float) = 4 * u * (1 - u)                 // 0 -> 1 -> 0
        if (t >= 0) for (part in move.split("+")) when (part) {      // moves in one step add up
            "float" -> dy += -0.08f * s * (0.5f - 0.5f * cos(TAU * t / 3.2f))
            "rock" -> tilt += 11f * sin(TAU * t / 3.2f)
            "revolve" -> { dx += 0.13f * s * cos(TAU * t / 3f); dy += 0.13f * s * sin(TAU * t / 3f) }
            "jump" -> {
                val p = t / 1.5f % 1f
                if (p < 0.8f) { dy += -0.26f * s * arc(p / 0.8f); sx = 0.96f; sy = 1.05f }
                else { val q = sin(PI.toFloat() * (p - 0.8f) / 0.2f); sx = 1 + 0.1f * q; sy = 1 - 0.12f * q }
            }
            "fall" -> {
                val p = t / 2.6f % 1f
                when {
                    p < 0.34f -> dy += -1.5f * s * (1 - (p / 0.34f) * (p / 0.34f))
                    p < 0.42f -> { val q = sin(PI.toFloat() * (p - 0.34f) / 0.08f); sx = 1 + 0.1f * q; sy = 1 - 0.12f * q }
                    p < 0.62f -> dy += -0.17f * s * arc((p - 0.42f) / 0.2f)
                    p < 0.78f -> dy += -0.04f * s * arc((p - 0.62f) / 0.16f)
                }
            }
        }

        // soft shadow on the ground under the object; it fades as the object rises
        val feet = cy + ground * s
        val lift = (1 + dy / (0.6f * s)).coerceIn(0f, 1f)
        val sr = spread * s * 1.25f
        if (sr > 1f) {
            fill.shader = RadialGradient(0f, 0f, sr, intArrayOf(Color.argb((90 * lift).toInt(), 0, 0, 0), Color.argb((40 * lift).toInt(), 0, 0, 0), Color.TRANSPARENT), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.save(); c.translate(cx + dx, feet); c.scale(1f, 0.3f); c.drawCircle(0f, 0f, sr, fill); c.restore()
            fill.shader = null
        }

        c.save()
        c.translate(cx + dx, cy + dy)
        c.rotate(tilt, 0f, ground * s)
        c.scale(sx, sy, 0f, ground * s)
        c.drawBitmap(sprite, null, RectF(-s / 2, -s / 2, s / 2, s / 2), smooth)
        c.restore()

        if (text && d.text != "none") {
            val (f1, f2) = Data.formats(ctx, d)
            val now = Date()
            val big = ink(ctx, d, true).apply { textSize = bigSize(d, cell); letterSpacing = -0.02f }
            val sub = ink(ctx, d, false).apply { alpha = 204; textSize = subSize(d, cell) }
            val (x, top) = textAt(d, w, h)
            c.drawText(SimpleDateFormat(f1, Locale.getDefault()).format(now), x, top + big.textSize * 0.9f, big)
            c.drawText(SimpleDateFormat(f2, Locale.getDefault()).format(now), x, top + big.textSize + sub.textSize * 1.15f, sub)
        }
        c.restore()
        // round the corners: whatever the object or its shadow painted outside the widget's shape is rubbed out
        val mask = layer("mask|$fw|$fh|$r", fw, fh, Bitmap.Config.ALPHA_8) { mc -> fill.shader = null; fill.style = Paint.Style.FILL; fill.color = Color.BLACK; mc.drawPath(shape, fill) }
        c.drawBitmap(mask, 0f, 0f, keep)

        if (d.bg == "glass") {
            fill.style = Paint.Style.STROKE; fill.strokeWidth = cell * 0.012f; fill.color = Color.argb(100, 255, 255, 255)
            c.drawPath(shape, fill)
            fill.style = Paint.Style.FILL
        }
    }
}
