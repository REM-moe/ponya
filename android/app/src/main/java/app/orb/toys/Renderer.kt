package app.orb.toys

import android.graphics.Bitmap
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.SwapChainFlags
import com.google.android.filament.Texture
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.gltfio.Animator
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.KTX1Loader
import com.google.android.filament.utils.Utils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executor
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws one 3D model off-screen into a square, transparent picture of the object alone.
 * No window or activity is needed, so it also runs from a widget tap.
 * Everything here must be called on one thread.
 */
/** [environment]: the bytes of a .ktx lighting environment, or null for plain flat light. */
class Renderer(private val size: Int, environment: ByteArray? = null) {
    /** [ground] and [spread]: where the feet are and how wide the model is, as fractions of the picture. */
    class Model(
        val asset: FilamentAsset, val animator: Animator, val clips: List<String>, val durations: FloatArray,
        val cx: Float, val cy: Float, val cz: Float, val scale: Float, val ground: Float, val spread: Float,
    )

    private val engine = Engine.create()
    private val swapChain = engine.createSwapChain(size, size, SwapChainFlags.CONFIG_TRANSPARENT or SwapChainFlags.CONFIG_READABLE)
    private val renderer = engine.createRenderer()
    private val scene = engine.createScene()
    private val view = engine.createView()
    private val camera = engine.createCamera(EntityManager.get().create())
    private val loader = AssetLoader(engine, UbershaderProvider(engine), EntityManager.get())
    private val pixels = ByteBuffer.allocateDirect(size * size * 4).order(ByteOrder.nativeOrder())
    private val raws = HashMap<Int, Bitmap>()      // one reusable picture per size asked for
    private var drawn = size
    private val inline = Executor { it.run() }
    @Volatile private var read = false
    private var slow = 0
    private var lite = false

    init {
        renderer.clearOptions = renderer.clearOptions.apply { clear = true; clearColor = doubleArrayOf(0.0, 0.0, 0.0, 0.0) }
        view.scene = scene
        view.camera = camera
        view.viewport = Viewport(0, 0, size, size)
        view.blendMode = View.BlendMode.TRANSLUCENT
        view.multiSampleAntiAliasingOptions = view.multiSampleAntiAliasingOptions.apply { enabled = true }

        // every model is scaled so its bounding sphere has radius 1; the camera looks 14 degrees down at it
        camera.setProjection(30.0, 1.0, 0.1, 50.0, Camera.Fov.VERTICAL)
        camera.lookAt(0.0, DISTANCE * sin(PITCH), DISTANCE * cos(PITCH), 0.0, 0.0, 0.0, 0.0, 1.0, 0.0)
        camera.setExposure(16f, 1f / 125f, 100f)

        light(1f, 0.97f, 0.92f, 70_000f, -0.45f, -1f, -0.7f, true)     // key, from the upper left; the object shades itself
        light(0.85f, 0.9f, 1f, 10_000f, 0.8f, 0.2f, -0.5f, false)      // cool fill from the right
        // a photo-studio environment lights the object from all round and gives shiny surfaces something to reflect
        scene.indirectLight = environment?.let { runCatching { KTX1Loader.createIndirectLight(engine, ByteBuffer.wrap(it), KTX1Loader.Options()).indirectLight }.getOrNull() }
            ?.apply { intensity = 32_000f }
            ?: IndirectLight.Builder().irradiance(1, floatArrayOf(1f, 1f, 1f)).intensity(16_000f).build(engine)
        view.ambientOcclusionOptions = view.ambientOcclusionOptions.apply { enabled = true }       // soft shade in creases
    }

    private fun light(r: Float, g: Float, b: Float, lux: Float, dx: Float, dy: Float, dz: Float, shadows: Boolean) {
        val e = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL).color(r, g, b).intensity(lux).direction(dx, dy, dz).castShadows(shadows).build(engine, e)
        scene.addEntity(e)
    }

    /** Parses a .glb file. Returns null when the bytes are not a model Filament can read. */
    fun load(glb: ByteArray): Model? {
        val asset = loader.createAsset(ByteBuffer.wrap(glb)) ?: return null
        // one resource loader per model: a shared one drops an earlier model's textures when the next model loads
        ResourceLoader(engine).loadResources(asset)
        val animator = asset.instance.animator       // must be taken before the source data is released
        asset.releaseSourceData()
        val c = asset.boundingBox.center
        val h = asset.boundingBox.halfExtent
        val radius = sqrt(h[0] * h[0] + h[1] * h[1] + h[2] * h[2])
        if (radius <= 0f || radius.isNaN()) { loader.destroyAsset(asset); return null }
        val n = animator.animationCount
        // how much of the picture one scene unit covers, from the camera set up above
        val perUnit = (cos(PITCH) / (DISTANCE * 0.268 * 2)).toFloat()
        return Model(
            asset, animator, List(n) { animator.getAnimationName(it).ifBlank { "Move ${it + 1}" } }, FloatArray(n) { animator.getAnimationDuration(it) },
            c[0], c[1], c[2], 1f / radius, h[1] / radius * perUnit, max(h[0], h[2]) / radius * perUnit,
        )
    }

    /**
     * Angles are in degrees. [clip] is the index of the model's own animation, or -1 for none.
     * The returned bitmap is reused by the next call: draw it before rendering again.
     */
    fun render(model: Model, pitch: Float, yaw: Float, roll: Float, clip: Int, time: Float, px: Int = size): Bitmap {
        // a smaller picture is drawn in a corner of the same surface: a quarter of the pixels, so moving frames stay cheap
        val side = px.coerceIn(64, size)
        if (side != drawn) { view.viewport = Viewport(0, 0, side, side); drawn = side }
        if (clip in model.clips.indices) {
            val length = model.durations[clip]
            model.animator.applyAnimation(clip, if (length > 0f) time % length else 0f)
            model.animator.updateBoneMatrices()
        } else if (model.clips.isNotEmpty()) {
            // ponytail: back to the first frame of the first clip, which is the rest pose for most models
            model.animator.applyAnimation(0, 0f)
            model.animator.updateBoneMatrices()
        }

        val r = rotation(pitch, yaw, roll)
        val s = model.scale
        // column-major: rotate * scale * translate(-model centre)
        val m = floatArrayOf(
            r[0] * s, r[3] * s, r[6] * s, 0f,
            r[1] * s, r[4] * s, r[7] * s, 0f,
            r[2] * s, r[5] * s, r[8] * s, 0f,
            -s * (r[0] * model.cx + r[1] * model.cy + r[2] * model.cz),
            -s * (r[3] * model.cx + r[4] * model.cy + r[5] * model.cz),
            -s * (r[6] * model.cx + r[7] * model.cy + r[8] * model.cz), 1f,
        )
        val tm = engine.transformManager
        tm.setTransform(tm.getInstance(model.asset.root), m)
        scene.addEntities(model.asset.entities)

        // the engine may skip a frame (the very first one, for instance); draw again until the pixels arrive
        read = false
        val began = System.nanoTime()
        var tries = 0
        while (!read && tries++ < 30) {
            pixels.clear()
            renderer.beginFrame(swapChain, System.nanoTime())
            renderer.render(view)
            renderer.readPixels(0, 0, side, side,
                Texture.PixelBufferDescriptor(pixels, Texture.Format.RGBA, Texture.Type.UBYTE, 1, 0, 0, 0, inline) { read = true })
            renderer.endFrame()
            engine.flushAndWait()
        }
        scene.removeEntities(model.asset.entities)
        val ms = (System.nanoTime() - began) / 1_000_000
        if (tries > 2) android.util.Log.d("orb", "frame needed $tries tries, $ms ms")
        // A slow phone gives up the two costliest touches (crease shading and edge smoothing) to keep moving smoothly.
        // First frames of a model are slow on any phone (shaders are being built), so only steady frames count.
        // ponytail: 20 ms for 30 steady frames in a row is a guess made on an emulator; tune it on a real old phone
        if (!lite) {
            slow = if (tries > 2) slow else if (ms > 20) slow + 1 else 0
            if (slow >= 30) {
                lite = true
                view.ambientOcclusionOptions = view.ambientOcclusionOptions.apply { enabled = false }
                view.multiSampleAntiAliasingOptions = view.multiSampleAntiAliasingOptions.apply { enabled = false }
                android.util.Log.d("orb", "slow phone: lighter rendering from now on")
            }
        }

        pixels.rewind()
        val raw = raws.getOrPut(side) { Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888) }
        raw.copyPixelsFromBuffer(pixels)
        return raw
    }

    /** Row-major 3x3 for yaw (around up), then pitch, then roll. */
    private fun rotation(pitch: Float, yaw: Float, roll: Float): FloatArray {
        val k = (Math.PI / 180).toFloat()
        val sx = sin(pitch * k); val cx = cos(pitch * k)
        val sy = sin(yaw * k); val cy = cos(yaw * k)
        val sz = sin(roll * k); val cz = cos(roll * k)
        return floatArrayOf(
            cy * cz + sy * sx * sz, -cy * sz + sy * sx * cz, sy * cx,
            cx * sz, cx * cz, -sx,
            -sy * cz + cy * sx * sz, sy * sz + cy * sx * cz, cy * cx,
        )
    }

    companion object {
        private const val PITCH = 0.244          // radians the camera looks down
        private const val DISTANCE = 4.18        // fits a radius-1 sphere with a small margin
        init { Filament.init(); Gltfio.init(); Utils.init() }
    }
}
