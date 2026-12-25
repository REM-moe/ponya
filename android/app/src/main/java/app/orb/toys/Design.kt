package app.orb.toys

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** One widget design. The app preview and the home-screen widget are both drawn from this. */
data class Design(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Untitled",
    val size: String = "2x2",            // 2x2, 4x2, 4x4
    val model: String = "potion",          // a built-in name, or the path of an imported .glb
    val scale: Float = 1f,
    val yaw: Float = 35f,
    val x: Float = 0f,                   // where the object sits, in object widths from the centre
    val y: Float = 0f,
    val bg: String = "gradient",         // none, solid, gradient, stars, photo, glass
    val c1: Int = 0xFFCDEF7A.toInt(),
    val c2: Int = 0xFF9BE3D3.toInt(),
    val radius: Float = 28f,
    val text: String = "none",           // none, or one of Data.SOURCES
    val font: String = "sans",           // sans, round, serif, mono
    val ink: Int = Color.WHITE,
    val motion: String = "none",         // none, spin, revolve, rock, float, jump, fall, tumble, clip
    val clip: String = "",               // the model's own animation, when motion is "clip"
    val play: String = "always",         // always, tap
    val speed: Float = 1f,
    val tx: Float = -1f,                 // where the text sits, as a share of the widget; negative = automatic
    val ty: Float = -1f,
    val note: String = "",               // the user's own words, or the name of what a countdown counts to
    val day: Long = 0L,                  // the countdown's target, in days since 1970
    val image: String = "",              // the file of the user's own background picture, when bg is "photo"
) {
    val cols get() = if (size == "2x2") 2 else 4
    val rows get() = if (size == "4x4") 4 else 2

    /**
     * The steps in order, read from [motion] ("spin+revolve,jump,clip:Walk"). More than one plays as a loop;
     * moves joined by + play together in one step.
     * ponytail: a comma or plus in a model's animation name would split it; the editor leaves such names out.
     */
    val steps get() = motion.split(",").map { if (it == "clip") "clip:$clip" else it }

    fun json(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("size", size).put("model", model)
        .put("scale", scale.toDouble()).put("yaw", yaw.toDouble()).put("x", x.toDouble()).put("y", y.toDouble())
        .put("bg", bg).put("c1", c1).put("c2", c2).put("radius", radius.toDouble())
        .put("text", text).put("font", font).put("ink", ink)
        .put("motion", motion).put("clip", clip).put("play", play).put("speed", speed.toDouble())
        .put("tx", tx.toDouble()).put("ty", ty.toDouble()).put("note", note).put("day", day).put("image", image)

    companion object {
        fun of(o: JSONObject): Design {
            val d = Design()
            fun f(k: String, v: Float) = o.optDouble(k, v.toDouble()).toFloat()
            return Design(
                o.optString("id", d.id), o.optString("name", d.name), o.optString("size", d.size), o.optString("model", d.model),
                f("scale", d.scale), f("yaw", d.yaw), f("x", d.x), f("y", d.y),
                o.optString("bg", d.bg), o.optInt("c1", d.c1), o.optInt("c2", d.c2), f("radius", d.radius),
                o.optString("text", d.text), o.optString("font", d.font), o.optInt("ink", d.ink),
                o.optString("motion", d.motion), o.optString("clip", d.clip), o.optString("play", d.play), f("speed", d.speed),
                f("tx", d.tx), f("ty", d.ty), o.optString("note", d.note), o.optLong("day", d.day), o.optString("image", d.image),
            )
        }
    }
}

private const val INK = 0xFF1B1C15.toInt()

private const val NIGHT = 0xFF0B1026.toInt()
private const val DUSK = 0xFF43217A.toInt()

// Every design is a working widget first: it tells the time, the weather, the battery. The 3D object is its face.
// In a small widget the object sits top right and the words bottom left.
private fun small(name: String, model: String, text: String, c1: Long, c2: Long, ink: Int, motion: String, bg: String = "gradient", scale: Float = 0.95f, yaw: Float = 25f, clip: String = "") =
    Design(name = name, model = model, scale = scale, yaw = yaw, x = 0.2f, y = -0.2f, bg = bg, c1 = c1.toInt(), c2 = c2.toInt(), text = text, font = "round", ink = ink, motion = motion, clip = clip)

val SAMPLES = listOf(
    Design(name = "Potion clock", size = "4x2", model = "potion", scale = 1.3f, yaw = 20f, c1 = 0xFFF6EFC8.toInt(), c2 = 0xFFCFE3A1.toInt(), text = "time", font = "round", ink = 0xFF2F3B1C.toInt(), motion = "float+rock"),
    small("Cocoa weather", "bunny", "weather", 0xFFFFE6CC, 0xFFFFC7A1, 0xFF5A2E17.toInt(), "rock"),
    small("Frog battery", "frog", "battery", 0xFFD3EFD2, 0xFFA9D8E8, INK, "float"),
    Design(name = "Juice shop day", size = "4x2", model = "juice", scale = 1.3f, c1 = 0xFFFFD3E0.toInt(), c2 = 0xFFFFF0D9.toInt(), text = "day", font = "serif", ink = 0xFF5A2338.toInt(), motion = "rock"),
)

val TEMPLATES = listOf(
    SAMPLES[0].copy(id = "s0"), SAMPLES[1].copy(id = "s1"), SAMPLES[2].copy(id = "s2"), SAMPLES[3].copy(id = "s3"),
    // counts down to the next 31 October
    Design(id = "t0", name = "Halloween countdown", size = "4x2", model = "halloween", scale = 1.3f, bg = "stars", c1 = 0xFF1B1030.toInt(), c2 = 0xFF5B2A6E.toInt(), text = "countdown", note = "Halloween",
        day = java.time.LocalDate.now().let { val h = it.withMonth(10).withDayOfMonth(31); if (h.isBefore(it)) h.plusYears(1) else h }.toEpochDay(), font = "round", motion = "clip"),
    Design(id = "t1", name = "Juice shop", size = "4x4", model = "juice", scale = 1.1f, c1 = 0xFFFFD3E0.toInt(), c2 = 0xFFFFF0D9.toInt(), text = "date", font = "round", ink = 0xFF5A2338.toInt(), motion = "spin", speed = 0.5f),
    small("Potion steps", "potion", "steps", 0xFFF6EFC8, 0xFFCFE3A1, 0xFF2F3B1C.toInt(), "float").copy(id = "t2"),
    Design(id = "t4", name = "Cloud station", size = "4x2", model = "cloud", scale = 1.3f, c1 = 0xFFBFE3FF.toInt(), c2 = 0xFFFFE3F1.toInt(), text = "weather", font = "round", ink = INK, motion = "clip"),
    small("Spooky alarm", "halloween", "alarm", 0xFF1B1030, 0xFF5B2A6E, Color.WHITE, "clip", bg = "stars").copy(id = "t3"),
)

/** Saved designs, and which design each home-screen widget shows. */
object Store {
    @Volatile private var cache: List<Design>? = null
    private fun prefs(c: Context) = c.getSharedPreferences("orb", Context.MODE_PRIVATE)

    fun designs(c: Context): List<Design> = cache ?: run {
        val saved = prefs(c).getString("designs", null)
        val list = if (saved == null) SAMPLES else runCatching {
            JSONArray(saved).let { a -> List(a.length()) { Design.of(a.getJSONObject(it)) } }
        }.getOrDefault(SAMPLES)
        cache = list
        list
    }

    fun save(c: Context, list: List<Design>) {
        cache = list
        prefs(c).edit().putString("designs", JSONArray(list.map { it.json() }).toString()).apply()
    }

    /** The next widget the launcher creates shows this design. */
    fun pending(c: Context, designId: String) = prefs(c).edit().putString("pending", designId).apply()

    fun boundId(c: Context, widgetId: Int): String? = prefs(c).getString("w_$widgetId", null)

    /** The design a widget shows. A new widget takes the design that was just added from the app. */
    fun bound(c: Context, widgetId: Int): Design? {
        val p = prefs(c)
        val id = p.getString("w_$widgetId", null) ?: p.getString("pending", null)?.also {
            p.edit().putString("w_$widgetId", it).remove("pending").apply()
        }
        val all = designs(c)
        // a widget added from the launcher's own list takes the newest design, and keeps it
        return all.find { it.id == id } ?: all.firstOrNull()?.also { if (id == null) p.edit().putString("w_$widgetId", it.id).apply() }
    }

    fun unbind(c: Context, widgetId: Int) = prefs(c).edit().remove("w_$widgetId").apply()

    fun modelsDir(c: Context) = File(c.filesDir, "models").apply { mkdirs() }
}
