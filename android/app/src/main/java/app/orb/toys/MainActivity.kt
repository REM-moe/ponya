@file:OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class,
)

package app.orb.toys

import kotlin.math.roundToInt
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.BorderStroke
import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItem
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App() }
    }

    override fun onResume() {
        super.onResume()
        // the app is in front, so Android lets the "Always" widgets start moving again; redrawing them in full
        // also repairs any widget the launcher is showing as an empty placeholder (after an update, for instance)
        Live.front = true
        BENCH = assets.list("").orEmpty().filter { it.startsWith("bench-") }.map { Triple(it.removeSuffix(".glb"), it.removePrefix("bench-").removeSuffix(".glb"), "Test model") }
        Live.refresh(this)
    }

    override fun onPause() {
        super.onPause()
        Live.front = false
    }
}

// ---------- look: one palette, one type family, one set of sizes ----------

private val Light = lightColorScheme(
    primary = Color(0xFF4C6700), onPrimary = Color.White, primaryContainer = Color(0xFFCDEF7A), onPrimaryContainer = Color(0xFF3A4F00),
    secondary = Color(0xFF5A6148), onSecondary = Color.White, secondaryContainer = Color(0xFFDEE6C5), onSecondaryContainer = Color(0xFF424A31),
    background = Color(0xFFFAFAEE), onBackground = Color(0xFF1B1C15), surface = Color(0xFFFAFAEE), onSurface = Color(0xFF1B1C15),
    surfaceContainerLow = Color(0xFFF4F4E8), surfaceContainer = Color(0xFFEEEFE3), surfaceContainerHigh = Color(0xFFE9E9DD), surfaceContainerHighest = Color(0xFFE3E3D7),
    onSurfaceVariant = Color(0xFF45483C), outline = Color(0xFF75786A), outlineVariant = Color(0xFFC5C8B7),
    inverseSurface = Color(0xFF303129), inverseOnSurface = Color(0xFFF1F1E5),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFB1D261), onPrimary = Color(0xFF253600), primaryContainer = Color(0xFF384E00), onPrimaryContainer = Color(0xFFCDEF7A),
    secondary = Color(0xFFC2CAAA), onSecondary = Color(0xFF2C331D), secondaryContainer = Color(0xFF424A31), onSecondaryContainer = Color(0xFFDEE6C5),
    background = Color(0xFF12140D), onBackground = Color(0xFFE3E3D7), surface = Color(0xFF12140D), onSurface = Color(0xFFE3E3D7),
    surfaceContainerLow = Color(0xFF1B1C15), surfaceContainer = Color(0xFF1F2019), surfaceContainerHigh = Color(0xFF292B23), surfaceContainerHighest = Color(0xFF34362D),
    onSurfaceVariant = Color(0xFFC5C8B7), outline = Color(0xFF8F9283), outlineVariant = Color(0xFF45483C),
    inverseSurface = Color(0xFFE3E3D7), inverseOnSurface = Color(0xFF303129),
)

private val Flex = FontFamily(listOf(400, 500, 600, 700).map {
    Font(R.font.google_sans_flex, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
})
private fun type(size: Int, line: Int, weight: Int, spacing: Float = 0f) =
    TextStyle(fontFamily = Flex, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(weight), letterSpacing = spacing.sp)
private val Type = Typography(
    displaySmall = type(36, 44, 600, -0.5f), titleLarge = type(22, 28, 600), titleMedium = type(16, 24, 600),
    bodyLarge = type(16, 24, 400), bodyMedium = type(14, 20, 400), bodySmall = type(12, 16, 500),
    labelLarge = type(14, 20, 600), labelMedium = type(12, 16, 500), labelSmall = type(11, 16, 500),
)

private val Card = RoundedCornerShape(28.dp)
private val Media = RoundedCornerShape(20.dp)
private val Bouncy = spring<Float>(dampingRatio = 0.5f, stiffness = 500f)
private val WALLS = listOf(R.drawable.wall_w1056, R.drawable.wall_w866, R.drawable.wall_w184, R.drawable.wall_w974, R.drawable.wall_w16)
private val SWATCHES = listOf(0xFFCDEF7A, 0xFFFFB59C, 0xFFB8C4FF, 0xFFF6B8E0, 0xFF9BE3D3, 0xFFFFE08A, 0xFF1B1C15, 0xFFFFFFFF).map { it.toInt() }
/** A model that ships with the app. Every one is the work of an artist who shared it under CC BY 4.0, so the name and link must stay. */
private class Made(val key: String, val name: String, val artist: String, val uid: String)
private val MADE = listOf(
    Made("potion", "Mushroom Potion", "Ergoni", "731600a7ec984f06a7f8ea248850859a"),
    Made("frog", "Magical Find", "Ergoni", "944ad1c760b14f3ca4f5a6039744bfdf"),
    Made("bunny", "Choco Bunny", "Ergoni", "583deedf74ab4df4a3f102b123d3382e"),
    Made("juice", "Juice Carton Shop", "Ergoni", "537db214710c4968a919a3c40ee6d18f"),
    Made("halloween", "Halloween", "LeafChan", "2ec65917ad7f4568850260567172cf10"),
    Made("cloud", "Cloud Station", "Alexa Kruckenberg", "26f81b24d83441ba88c7e80a52adbaaf"),
)
// Heavy test models: any asset named bench-*.glb. Only the "bench" build has them (src/bench/assets); the Play build has none.
private var BENCH = emptyList<Triple<String, String, String>>()
private val BUILT_IN get() = MADE.map { Triple(it.key, it.name, "by ${it.artist}") } + BENCH
private val MOVES = listOf("none" to "None", "spin" to "Spin", "revolve" to "Revolve", "rock" to "Rock", "float" to "Float", "jump" to "Jump", "fall" to "Fall", "tumble" to "Tumble")
private class Tool(val name: String, val icon: ImageVector, val filled: ImageVector)
private val TOOLS = listOf(
    Tool("Object", Icons.DeployedCode, Icons.DeployedCodeFill), Tool("Size", Icons.AspectRatio, Icons.AspectRatioFill),
    Tool("Background", Icons.Palette, Icons.PaletteFill), Tool("Text", Icons.Title, Icons.TitleFill), Tool("Motion", Icons.Animation, Icons.AnimationFill),
)

private fun wall(key: String) = WALLS[(key.hashCode() and 0x7fffffff) % WALLS.size]
private fun modelName(key: String) = BUILT_IN.find { it.first == key }?.second ?: File(key).nameWithoutExtension
private fun moveName(step: String): String = if ("+" in step) step.split("+").joinToString(" + ") { moveName(it) } else if (step.startsWith("clip:")) step.drop(5).replace('_', ' ').trim().ifEmpty { "Animated" } else MOVES.find { it.first == step }?.second ?: step
private fun about(d: Design) = "${d.cols} × ${d.rows} · " + if (d.motion == "none") "Still" else d.steps.joinToString(" → ") { moveName(it) }
private fun imported(ctx: Context) = Store.modelsDir(ctx).listFiles().orEmpty().filter { it.extension == "glb" }.sortedBy { it.name }.map { it.path }

/** Copies a picked file into the app. Returns its path, or null when it is not a .glb or is over 40 MB. */
private fun importModel(ctx: Context, uri: Uri): String? = runCatching {
    val out = ByteArrayOutputStream()
    ctx.contentResolver.openInputStream(uri)!!.use { input ->
        val chunk = ByteArray(1 shl 16)
        while (true) {
            val n = input.read(chunk); if (n < 0) break
            out.write(chunk, 0, n)
            if (out.size() > 40 shl 20) return null
        }
    }
    val bytes = out.toByteArray()
    if (bytes.size < 12 || String(bytes, 0, 4, Charsets.US_ASCII) != "glTF") return null
    var name = "model"
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) name = it.getString(0) ?: name }
    name = name.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9 _-]"), "").trim().take(40).ifEmpty { "model" }
    // never write over an earlier import: widgets may be using it
    val taken = Store.modelsDir(ctx).list().orEmpty().toSet()
    val free = generateSequence(1) { it + 1 }.map { if (it == 1) name else "$name $it" }.first { "$it.glb" !in taken }
    File(Store.modelsDir(ctx), "$free.glb").apply { writeBytes(bytes) }.path
}.getOrNull()

// ---------- app ----------

@Composable
private fun App() {
    val ctx = LocalContext.current
    var dark by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var designs by remember { mutableStateOf(Store.designs(ctx)) }
    var models by remember { mutableStateOf(imported(ctx)) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf(Design()) }       // what the editor is changing
    var open by remember { mutableStateOf(false) }
    var hero by remember { mutableStateOf("") }               // the card the editor preview grows out of
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun say(message: String) { scope.launch { snack.showSnackbar(message) } }
    fun edit(d: Design, from: String) { draft = d; hero = from; open = true }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val path = withContext(Dispatchers.IO) { importModel(ctx, uri) }      // a big file takes a moment; keep the screen responsive
            if (path == null) say("That file is not a .glb model, or it is over 40 MB.")
            else { models = imported(ctx); tab = 2; edit(Design(name = modelName(path), model = path), "") }
        }
    }
    val import = { picker.launch(arrayOf("*/*")) }

    BackHandler(open) { open = false }
    val night = dark ?: isSystemInDarkTheme()
    MaterialExpressiveTheme(colorScheme = if (night) Dark else Light, motionScheme = MotionScheme.expressive(), typography = Type) {
        // the Surface is what gives text its colour: without it, text stays black in the dark theme
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { SharedTransitionLayout {
            AnimatedContent(open, label = "screen") { editing ->
                if (editing) {
                    val saved = designs.any { it.id == draft.id }
                    Editor(
                        d = draft, saved = saved, models = BUILT_IN.map { it.first } + models, share = this@SharedTransitionLayout, scope = this, hero = hero,
                        onChange = { draft = it }, onBack = { open = false },
                        onDelete = { designs = designs.filter { it.id != draft.id }; Store.save(ctx, designs); Live.refresh(ctx); open = false },
                        onAdd = {
                            val d = draft
                            designs = if (saved) designs.map { if (it.id == d.id) d else it } else listOf(d) + designs
                            Store.save(ctx, designs)
                            val placed = Live.ids(ctx).any { Store.boundId(ctx, it) == d.id }
                            val asked = !placed && Live.pin(ctx, d)
                            Live.refresh(ctx)
                            hero = "w-${d.id}"; tab = 0; open = false
                            // "placed" can be wrong when the launcher kept a widget it never showed, so always leave a way to add one
                            if (placed) scope.launch {
                                if (snack.showSnackbar("Saved. Your widget is updated.", "Add another") == SnackbarResult.ActionPerformed) Live.pin(ctx, d)
                            } else if (!asked) say("Saved. Add it from your launcher's widget list.") else scope.launch {
                                // Some launchers (Realme, Oppo, Xiaomi) drop the request without a word unless a permission is switched on.
                                // A launcher that does ask covers the app with its own box; if nothing covered us and no widget appeared, say how to add it by hand.
                                val before = Live.ids(ctx).size
                                delay(2500)
                                if (Live.front && Live.ids(ctx).size == before) snack.showSnackbar("Saved. If no box appeared, long-press your home screen, open Widgets and pick Ponya.", duration = SnackbarDuration.Long)
                            }
                        },
                    )
                } else {
                    Tabs(
                        tab = tab, onTab = { tab = it }, designs = designs, models = models, snack = snack, share = this@SharedTransitionLayout, scope = this,
                        onOpen = { d -> edit(d, "w-${d.id}") },
                        onTemplate = { t -> edit(t.copy(id = UUID.randomUUID().toString()), "w-${t.id}") },
                        onModel = { key -> edit(Design(name = modelName(key), model = key), "") },
                        // widgets still using a deleted file fall back to the dice
                        onForget = { key -> File(key).delete(); models = imported(ctx); say("Deleted ${modelName(key)}.") },
                        onBlank = { edit(Design(), "") }, onImport = import, onTheme = { dark = !night },
                    )
                }
            }
        } }
    }
}

// ---------- the three tabs ----------

@Composable
private fun Tabs(
    tab: Int, onTab: (Int) -> Unit, designs: List<Design>, models: List<String>, snack: SnackbarHostState,
    share: SharedTransitionScope, scope: AnimatedVisibilityScope,
    onOpen: (Design) -> Unit, onTemplate: (Design) -> Unit, onModel: (String) -> Unit, onForget: (String) -> Unit, onBlank: () -> Unit, onImport: () -> Unit, onTheme: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val nav = listOf(Triple("Widgets", Icons.Widgets, Icons.WidgetsFill), Triple("Templates", Icons.AutoAwesomeMosaic, Icons.AutoAwesomeMosaicFill), Triple("Models", Icons.DeployedCode, Icons.DeployedCodeFill))
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        AnimatedContent(tab, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(90)) }, label = "tab") { t ->
            when (t) {
                0 -> Gallery("Widgets", designs, share, scope, onOpen, action = { IconButton(onTheme) { Icon(Icons.Contrast, "Switch theme") } })
                1 -> Gallery("Templates", TEMPLATES, share, scope, onTemplate)
                else -> Models(models, onModel, onForget)
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 88.dp))
        // floating navigation: a pill on the left, the screen's main action on the right
        Box(Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(16.dp)) {
            Surface(shape = CircleShape, color = colors.surfaceContainerHigh, shadowElevation = 3.dp) {
                Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    nav.forEachIndexed { i, (label, icon, filled) ->
                        val on = tab == i
                        val fill by animateColorAsState(if (on) colors.secondaryContainer else Color.Transparent, label = "nav")
                        Row(
                            Modifier.height(48.dp).clip(CircleShape).background(fill).clickable { onTab(i) }
                                .animateContentSize(spring(dampingRatio = 0.65f, stiffness = 400f)).padding(horizontal = if (on) 16.dp else 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(if (on) filled else icon, label, tint = if (on) colors.onSecondaryContainer else colors.onSurfaceVariant)
                            if (on) Text(label, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge, color = colors.onSecondaryContainer, maxLines = 1)
                        }
                    }
                }
            }
        }
        // in a box of its own: sharing a row with the navigation squeezed the menu labels into a narrow column
        Box(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp)) {
            when (tab) {
                0 -> FloatingActionButtonMenu(
                    expanded = menu,
                    button = {
                        ToggleFloatingActionButton(checked = menu, onCheckedChange = { menu = it }) {
                            Icon(Icons.Add, "New widget", Modifier.rotate(checkedProgress * 135f))
                        }
                    },
                ) {
                    FloatingActionButtonMenuItem(onClick = { menu = false; onTab(1) }, icon = { Icon(Icons.AutoAwesomeMosaic, null) }, text = { Text("From a template") })
                    FloatingActionButtonMenuItem(onClick = { menu = false; onImport() }, icon = { Icon(Icons.UploadFile, null) }, text = { Text("From my 3D file") })
                    FloatingActionButtonMenuItem(onClick = { menu = false; onBlank() }, icon = { Icon(Icons.CropSquare, null) }, text = { Text("Blank widget") })
                }
                2 -> ExtendedFloatingActionButton(onClick = onImport, icon = { Icon(Icons.Add, null) }, text = { Text("Import") })
            }
        }
    }
}

@Composable
private fun Title(text: String, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp).height(64.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.displaySmall)
        action()
    }
}

@Composable
private fun Gallery(title: String, items: List<Design>, share: SharedTransitionScope, scope: AnimatedVisibilityScope, onOpen: (Design) -> Unit, action: @Composable () -> Unit = {}) {
    LazyVerticalGrid(
        GridCells.Fixed(2), Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(span = { GridItemSpan(2) }) { Title(title, action) }
        itemsIndexed(items, key = { _, d -> d.id }, span = { _, d -> GridItemSpan(if (d.cols == 4) 2 else 1) }) { i, d ->
            Tile(i, d.name, about(d), wall(d.id), onClick = { onOpen(d) }) {
                LiveWidget(d, 52.dp, with(share) { Modifier.sharedBounds(rememberSharedContentState("w-${d.id}"), scope) }, keep = true)
            }
        }
    }
}

/** The one card used for widgets, templates and models. It rises in, and gives a little when pressed. */
@Composable
private fun Tile(index: Int, name: String, note: String, wall: Int?, onClick: () -> Unit, media: @Composable () -> Unit) {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(index * 55L); enter.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 300f)) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.96f else 1f, Bouncy, label = "press")
    Surface(
        onClick = onClick, shape = Card, color = MaterialTheme.colorScheme.surfaceContainer, interactionSource = source,
        modifier = Modifier.graphicsLayer {
            alpha = enter.value.coerceIn(0f, 1f); translationY = (1 - enter.value) * 28.dp.toPx()
            scaleX = press * (0.92f + 0.08f * enter.value); scaleY = scaleX
        },
    ) {
        Column(Modifier.padding(8.dp)) {
            Box(Modifier.fillMaxWidth().height(170.dp).clip(Media).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                if (wall != null) Image(painterResource(wall), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                media()
            }
            Column(Modifier.padding(start = 8.dp, top = 12.dp, end = 8.dp, bottom = 8.dp)) {
                Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(note, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Models(imported: List<String>, onModel: (String) -> Unit, onForget: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    val all = BUILT_IN + imported.map { Triple(it, modelName(it), "Imported") }
    val shown = all.filter { (filter == "All" || (it.third == "Imported") == (filter == "Imported")) && it.second.contains(query.trim(), ignoreCase = true) }
    LazyVerticalGrid(
        GridCells.Fixed(2), Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            Column {
                Title("Models")
                Surface(Modifier.fillMaxWidth().height(56.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Icon(Icons.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) Text("Search models", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            BasicTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface), cursorBrush = SolidColor(MaterialTheme.colorScheme.primary))
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Chips(listOf("All", "Built in", "Imported").map { it to it }, filter) { filter = it }
                Spacer(Modifier.height(16.dp))
            }
        }
        if (shown.isEmpty()) item(span = { GridItemSpan(2) }) {
            Text(
                if (filter == "Imported") "Nothing imported yet. Bring in any .glb file to use it in a widget." else "No model matches that.",
                Modifier.padding(32.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        itemsIndexed(shown, key = { _, m -> m.first }) { i, (key, name, tag) ->
            Box {
                Tile(i, name, tag, null, onClick = { onModel(key) }) { Thumb(key, Modifier.fillMaxSize()) }
                if (tag == "Imported") IconButton({ onForget(key) }, Modifier.align(Alignment.TopEnd).padding(8.dp)) { Icon(Icons.Delete, "Delete $name") }
            }
        }
        item(span = { GridItemSpan(2) }) { Credits() }
    }
}

/** Who made the built-in models. Each row opens the artist's page for that model. */
@Composable
private fun Credits() {
    val ctx = LocalContext.current
    Column(Modifier.padding(top = 24.dp)) {
        Text("Artist credits", style = MaterialTheme.typography.titleLarge)
        Text("The built-in models are the work of these artists, shared under the Creative Commons Attribution 4.0 licence. Tap one to see the original.",
            Modifier.padding(top = 8.dp, bottom = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MADE.forEach { made ->
            ListItem(
                headlineContent = { Text(made.name) },
                supportingContent = { Text("by ${made.artist} · CC BY 4.0 · sketchfab.com") },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://sketchfab.com/3d-models/${made.uid}"))) }
                },
            )
        }
        // Google Play asks for the privacy policy to be reachable from inside the app
        ListItem(
            headlineContent = { Text("Privacy policy") },
            supportingContent = { Text("No accounts, no ads, no analytics") },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/REM-moe/ponya-privacy"))) }
            },
        )
    }
}

// ---------- live pictures from the 3D engine ----------

/** The widget exactly as the home screen will show it, redrawn about 30 times a second while it moves. */
@Composable
private fun LiveWidget(d: Design, cell: Dp, modifier: Modifier = Modifier, burstUntil: Long = 0L, keep: Boolean = false) {
    val ctx = LocalContext.current.applicationContext
    val (w, h) = with(LocalDensity.current) { (cell * d.cols).roundToPx() to (cell * d.rows).roundToPx() }
    // [keep]: the last picture is stored, so the card is filled the moment the app opens, before the 3D engine has started
    val still = File(ctx.cacheDir, "still-${d.copy(name = "").hashCode()}-$w.png")
    var frame by remember(d.id) { mutableStateOf(if (keep) runCatching { BitmapFactory.decodeFile(still.path)?.asImageBitmap() }.getOrNull() else null) }
    LaunchedEffect(d, w, h, burstUntil) {
        var stored = !keep || still.exists()
        while (true) {
            // behind the home screen nobody sees these previews, and drawing them would steal the widgets' frames
            if (!Live.front) { delay(300); continue }
            val playing = d.motion != "none" && (d.play == "always" || SystemClock.uptimeMillis() < burstUntil)
            val t = if (playing) Studio.clock() else -1f
            // while it plays, the one preview on screen can afford a sharper object than a home screen full of widgets can
            runCatching { Studio.on { Studio.frame(ctx, d, w, h, t, true, sharp = playing) } }.onSuccess {
                frame = it.asImageBitmap()
                if (!stored) {
                    stored = true
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val old = ctx.cacheDir.listFiles { f -> f.name.startsWith("still-") }.orEmpty()
                            if (old.size > 40) old.forEach { f -> f.delete() }      // pictures of designs that no longer exist
                            still.outputStream().use { out -> it.compress(Bitmap.CompressFormat.PNG, 100, out) }
                        }
                    }
                }
            }
            if (playing) { delay(33); continue }
            // A still preview is drawn quickly first, so sliders follow the finger, then once more at full detail when the hand rests.
            // A new nudge restarts this whole effect, which cancels the wait.
            delay(160)
            runCatching { Studio.on { Studio.frame(ctx, d, w, h, -1f, true, sharp = true) } }.onSuccess { frame = it.asImageBitmap() }
            if (d.text != "none") delay(15_000) else break     // a still widget only needs its clock kept fresh
        }
    }
    Box(modifier.size(cell * d.cols, cell * d.rows)) { frame?.let { Image(it, d.name, Modifier.fillMaxSize()) } }
}

/** A model on its own, for pickers and the model list. */
@Composable
private fun Thumb(key: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current.applicationContext
    val picture by produceState<ImageBitmap?>(null, key) { value = runCatching { Studio.on { Studio.thumb(ctx, key) } }.getOrNull()?.asImageBitmap() }
    picture?.let { Image(it, modelName(key), modifier) }
}

// ---------- editor ----------

@Composable
private fun Editor(
    d: Design, saved: Boolean, models: List<String>, share: SharedTransitionScope, scope: AnimatedVisibilityScope, hero: String,
    onChange: (Design) -> Unit, onBack: () -> Unit, onAdd: () -> Unit, onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var tool by rememberSaveable { mutableIntStateOf(0) }
    var burst by remember { mutableLongStateOf(0L) }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(d.model, d.size, d.bg, d.motion, d.clip, d.text, burst) { pop.snapTo(0.92f); pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 400f)) }
    val latest by rememberUpdatedState(d)
    val change by rememberUpdatedState(onChange)
    val cell = 68.dp
    val density = LocalDensity.current

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(start = 4.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.ArrowBack, "Back") }
            BasicTextField(
                d.name, { onChange(d.copy(name = it.take(40))) }, Modifier.weight(1f).padding(8.dp), singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(color = colors.onSurface), cursorBrush = SolidColor(colors.primary),
            )
            if (saved) IconButton(onDelete) { Icon(Icons.Delete, "Delete this widget") }
            Button(onAdd) { Text(if (saved) "Save" else "Add") }
        }

        // the preview: tap plays the motion, a finger drags the object, even half out of the widget
        Box(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(304.dp).clip(Card).background(colors.surfaceContainerHighest)
                .pointerInput(Unit) { detectTapGestures { burst = SystemClock.uptimeMillis() + 2800 } }
                .pointerInput(Unit) {
                    var onText = false      // a drag that starts on the text moves the text; anywhere else moves the object
                    detectDragGestures(onDragStart = { at ->
                        val now = latest
                        val w = (cell * now.cols).toPx(); val h = (cell * now.rows).toPx()
                        onText = now.text != "none" && Scene.textBox(now, w, h).contains(at.x - (size.width - w) / 2, at.y - (size.height - h) / 2)
                    }) { input, drag ->
                        input.consume()
                        val now = latest
                        val w = (cell * now.cols).toPx(); val h = (cell * now.rows).toPx()
                        if (onText) {
                            val (x, y) = Scene.textAt(now, w, h)
                            change(now.copy(tx = ((x + drag.x) / w).coerceIn(-0.3f, 0.95f), ty = ((y + drag.y) / h).coerceIn(-0.3f, 0.95f)))
                        } else {
                            val side = Scene.side(now, w, h)
                            change(now.copy(x = (now.x + drag.x / side).coerceIn(-0.8f, 0.8f), y = (now.y + drag.y / side).coerceIn(-0.8f, 0.8f)))
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(wall(hero.ifEmpty { d.id })), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            val shared = if (hero.isEmpty()) Modifier else with(share) { Modifier.sharedBounds(rememberSharedContentState(hero), scope) }
            LiveWidget(d, cell, shared.graphicsLayer { scaleX = pop.value; scaleY = pop.value }, burst)
        }

        Spacer(Modifier.height(16.dp))
        Surface(Modifier.fillMaxSize(), shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color = colors.surfaceContainerLow) {
            Box {
                AnimatedContent(
                    tool, label = "panel",
                    transitionSpec = {
                        val way = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(spring(dampingRatio = 0.7f, stiffness = 400f)) { way * it / 6 } + fadeIn(tween(160))) togetherWith fadeOut(tween(90))
                    },
                ) { t ->
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        Text(TOOLS[t].name, style = MaterialTheme.typography.titleLarge)
                        when (t) {
                            0 -> ObjectPanel(d, models, onChange)
                            1 -> SizePanel(d, onChange)
                            2 -> BackgroundPanel(d, onChange)
                            3 -> TextPanel(d, onChange)
                            else -> MotionPanel(d, onChange)
                        }
                    }
                }
                Toolbar(tool, { tool = it }, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp))
            }
        }
    }
}

/** The floating toolbar. One highlight slides between the tools on a spring. */
@Composable
private fun Toolbar(tool: Int, onTool: (Int) -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = CircleShape, color = colors.surfaceContainerHigh, shadowElevation = 3.dp) {
        Box(Modifier.padding(8.dp)) {
            val x by animateDpAsState(52.dp * tool, spring(dampingRatio = 0.55f, stiffness = 380f), label = "highlight")
            Box(Modifier.offset(x = x).size(48.dp).background(colors.secondaryContainer, RoundedCornerShape(16.dp)))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TOOLS.forEachIndexed { i, t ->
                    val grow by animateFloatAsState(if (i == tool) 1.12f else 1f, Bouncy, label = "icon")
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).clickable { onTool(i) }, contentAlignment = Alignment.Center) {
                        Icon(if (i == tool) t.filled else t.icon, t.name, Modifier.scale(grow), tint = if (i == tool) colors.onSecondaryContainer else colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ObjectPanel(d: Design, models: List<String>, onChange: (Design) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Field("Model") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {      // no object at all: a widget of words on a background
                val on = d.model == "none"
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(if (on) 20.dp else 32.dp)).background(if (on) colors.primaryContainer else colors.surfaceContainerHighest)
                        .clickable { onChange(d.copy(model = "none", clip = "", motion = "none")) },
                    contentAlignment = Alignment.Center,
                ) { Text("None", style = MaterialTheme.typography.labelMedium) }
            }
            items(models, key = { it }) { key ->
                val on = key == d.model
                val corner by animateDpAsState(if (on) 20.dp else 32.dp, spring(dampingRatio = 0.5f, stiffness = 400f), label = "corner")
                val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
                Box(
                    Modifier.size(64.dp).clip(shape).background(if (on) colors.primaryContainer else colors.surfaceContainerHighest)
                        .then(if (on) Modifier.border(2.dp, colors.primary, shape) else Modifier)
                        .clickable { onChange(d.copy(model = key, clip = "")) },
                ) { Thumb(key, Modifier.fillMaxSize()) }
            }
        }
    }
    SliderField("Size", d.scale, 0.5f..2.5f, "%.1f×".format(d.scale)) { onChange(d.copy(scale = it)) }
    SliderField("Turn", d.yaw, -180f..180f, "${d.yaw.toInt()}°") { onChange(d.copy(yaw = it)) }
    Text("Drag the object on the preview to place it. It can sit half outside the widget.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
}

@Composable
private fun SizePanel(d: Design, onChange: (Design) -> Unit) {
    Field("Widget size") { Segments(listOf("2x2" to "2 × 2", "4x2" to "4 × 2", "4x4" to "4 × 4"), d.size) { onChange(d.copy(size = it)) } }
    SliderField("Corners", d.radius, 0f..48f, "${d.radius.toInt()} dp") { onChange(d.copy(radius = it)) }
}

/**
 * Copies a picture the user chose into the app, at most 1200 px on its long side, and returns the file's path.
 * ponytail: old pictures are never deleted; clear them when a design is deleted if storage ever matters.
 */
private fun keepPicture(ctx: Context, uri: Uri): String {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
    val options = BitmapFactory.Options().apply { inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 1200) }
    val picture = ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options) }!!
    val file = File(File(ctx.filesDir, "backgrounds").apply { mkdirs() }, "${UUID.randomUUID()}.jpg")
    file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    return file.path
}

@Composable
private fun BackgroundPanel(d: Design, onChange: (Design) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(d)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val file = withContext(Dispatchers.IO) { runCatching { keepPicture(ctx, uri) }.getOrNull() }
            if (file != null) onChange(latest.copy(bg = "photo", image = file))
        }
    }
    val choose = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    Field("Fill") {
        Chips(listOf("none" to "None", "solid" to "Solid", "gradient" to "Gradient", "stars" to "Stars", "photo" to "Photo", "glass" to "Glass"), d.bg) {
            if (it == "photo" && d.image.isEmpty()) choose() else onChange(d.copy(bg = it))
        }
    }
    AnimatedVisibility(d.bg == "photo") { FilledTonalButton(onClick = choose) { Text("Choose another photo") } }
    AnimatedVisibility(d.bg == "solid" || d.bg == "gradient" || d.bg == "stars") { Field("Colour") { Swatches(d.c1) { onChange(d.copy(c1 = it)) } } }
    AnimatedVisibility(d.bg == "gradient" || d.bg == "stars") { Field("Fades to") { Swatches(d.c2) { onChange(d.copy(c2 = it)) } } }
}

@Composable
private fun TextPanel(d: Design, onChange: (Design) -> Unit) {
    val ctx = LocalContext.current
    val latest by rememberUpdatedState(d)
    var wanted by remember { mutableStateOf("") }
    // calendar, steps and weather need the user's say-so; the text switches over once they have answered
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onChange(latest.copy(text = wanted)) }
    Field("Shows") {
        Chips(Data.SOURCES, d.text) { source ->
            val permission = Data.permission(source)
            if (permission != null && ctx.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) { wanted = source; ask.launch(permission) }
            else onChange(d.copy(text = source))
        }
    }
    AnimatedVisibility(d.text == "note" || d.text == "countdown") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedTextField(
                d.note, { onChange(d.copy(note = it.take(24))) }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(if (d.text == "note") "Your text" else "Counting to") },
            )
            if (d.text == "countdown") FilledTonalButton({
                val start = if (d.day == 0L) LocalDate.now() else LocalDate.ofEpochDay(d.day)
                DatePickerDialog(ctx, { _, y, m, day -> onChange(latest.copy(day = LocalDate.of(y, m + 1, day).toEpochDay())) }, start.year, start.monthValue - 1, start.dayOfMonth).show()
            }) { Text(if (d.day == 0L) "Pick a date" else LocalDate.ofEpochDay(d.day).toString()) }
        }
    }
    AnimatedVisibility(d.text != "none") {
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Text("Drag the text on the preview to move it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Field("Typeface") { Segments(listOf("sans" to "Sans", "round" to "Round", "serif" to "Serif", "mono" to "Mono"), d.font) { onChange(d.copy(font = it)) } }
            Field("Colour") { Swatches(d.ink) { onChange(d.copy(ink = it)) } }
        }
    }
}

@Composable
private fun MotionPanel(d: Design, onChange: (Design) -> Unit) {
    val ctx = LocalContext.current.applicationContext
    // the animations that came inside the model file
    val clips by produceState(emptyList<String>(), d.model) { value = runCatching { Studio.on { Studio.clips(ctx, d.model) } }.getOrDefault(emptyList()).take(6) }
    val colors = MaterialTheme.colorScheme
    val steps = d.steps.filter { it != "none" }
    val now by rememberUpdatedState(d)
    val order by rememberUpdatedState(steps)
    fun set(list: List<String>) = onChange(now.copy(motion = list.joinToString(",").ifEmpty { "none" }, clip = ""))
    // which step is on screen right now, so its card can light up
    val playing by produceState(-1, d) {
        while (true) { if (Live.front) value = runCatching { Studio.on { Studio.at(ctx, d, Studio.clock() * d.speed).first } }.getOrDefault(-1); delay(120) }
    }
    var chosen by remember { mutableStateOf(0) }            // the step being edited; one past the end means a new step
    val sel = chosen.coerceAtMost(steps.size)
    var carried by remember { mutableStateOf(-1) }          // the step under the finger while reordering
    var shift by remember { mutableStateOf(0f) }
    val slot = with(LocalDensity.current) { 112.dp.toPx() } // one card and its gap
    val card = RoundedCornerShape(16.dp)

    Field("Steps", if (steps.size > 1) "Loops" else null) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            steps.forEachIndexed { i, step ->
                val on = steps.size > 1 && i == playing
                val held = i == carried
                val fill by animateColorAsState(if (on) colors.primary else colors.secondaryContainer, label = "step")
                val grow by animateFloatAsState(if (held) 1.08f else 1f, Bouncy, label = "grow")
                Surface(
                    onClick = { chosen = i }, shape = card, color = fill, contentColor = if (on) colors.onPrimary else colors.onSecondaryContainer,
                    shadowElevation = if (held) 6.dp else 0.dp,
                    border = if (i == sel) BorderStroke(2.dp, colors.primary) else null,
                    modifier = Modifier.zIndex(if (held) 1f else 0f).graphicsLayer { scaleX = grow; scaleY = grow; translationX = if (held) shift else 0f }
                        // hold, then drag sideways: the card swaps places as it passes its neighbours
                        .pointerInput(Unit) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { carried = i; shift = 0f; chosen = i },
                                onDragEnd = { carried = -1 }, onDragCancel = { carried = -1 },
                            ) { input, drag ->
                                input.consume()
                                shift += drag.x
                                val to = (carried + (shift / slot).roundToInt()).coerceIn(0, order.lastIndex)
                                if (carried in order.indices && to != carried) {
                                    set(order.toMutableList().apply { add(to, removeAt(carried)) })
                                    shift -= (to - carried) * slot
                                    carried = to; chosen = to
                                }
                            }
                        },
                ) {
                    Column(Modifier.size(104.dp, 96.dp).padding(12.dp)) {
                        Text("${i + 1}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(bottom = 4.dp))
                        step.split("+").forEach { Text(moveName(it), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
            if (steps.size < 8) Surface(
                onClick = { chosen = steps.size }, shape = card, color = colors.surfaceContainerHighest, contentColor = colors.onSurfaceVariant,
                border = if (sel == steps.size) BorderStroke(2.dp, colors.primary) else null,
            ) { Box(Modifier.size(104.dp, 96.dp), contentAlignment = Alignment.Center) { Icon(Icons.Add, "New step") } }
        }
    }
    Field(if (sel < steps.size) "Step ${sel + 1} does" else "New step does") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val parts = steps.getOrNull(sel)?.split("+").orEmpty()
            Chips(MOVES.drop(1) + clips.filter { ',' !in it && '+' !in it }.map { "clip:$it" to moveName("clip:$it") }, parts.toSet()) { move ->
                // up to three at once; a model plays one of its own animations at a time
                val next = if (move in parts) parts - move else ((if (move.startsWith("clip:")) parts.filterNot { it.startsWith("clip:") } else parts) + move).takeLast(3)
                val list = steps.toMutableList()
                if (sel == list.size) list += next.joinToString("+") else if (next.isEmpty()) list.removeAt(sel) else list[sel] = next.joinToString("+")
                chosen = sel
                set(list)
            }
            Text("Pick several to play them together. Untick all to remove the step. Hold a step and drag to reorder.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
    AnimatedVisibility(d.motion != "none") {
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Field("Plays") { Segments(listOf("always" to "Always", "tap" to "On tap"), d.play) { onChange(d.copy(play = it)) } }
            SliderField("Speed", d.speed, 0.4f..2.5f, "%.1f×".format(d.speed)) { onChange(d.copy(speed = it)) }
        }
    }
}

// ---------- controls ----------

@Composable
private fun Field(label: String, value: String? = null, content: @Composable () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (value != null) Text(value, style = MaterialTheme.typography.labelLarge)
        }
        content()
    }
}

@Composable
private fun SliderField(label: String, value: Float, range: ClosedFloatingPointRange<Float>, shown: String, onChange: (Float) -> Unit) =
    Field(label, shown) { Slider(value, onChange, valueRange = range) }

/** Connected button group: the chosen button turns round, a pressed one widens and squeezes its neighbours. */
@Composable
private fun Segments(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val soft = spring<Dp>(dampingRatio = 0.5f, stiffness = 500f)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { i, (key, label) ->
            val on = key == selected
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val inner = if (pressed) 4.dp else 8.dp
            val weight by animateFloatAsState(if (pressed) 1.35f else 1f, Bouncy, label = "weight")
            val left by animateDpAsState(if (on || i == 0) 20.dp else inner, soft, label = "left")
            val right by animateDpAsState(if (on || i == options.lastIndex) 20.dp else inner, soft, label = "right")
            val fill by animateColorAsState(if (on) colors.primary else colors.surfaceContainerHighest, label = "fill")
            val l = left.coerceAtLeast(0.dp); val r = right.coerceAtLeast(0.dp)
            Surface(
                onClick = { onSelect(key) }, modifier = Modifier.weight(weight.coerceAtLeast(0.5f)).height(40.dp), shape = RoundedCornerShape(l, r, r, l),
                color = fill, contentColor = if (on) colors.onPrimary else colors.onSurfaceVariant, interactionSource = source,
            ) {
                Box(contentAlignment = Alignment.Center) { Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
            }
        }
    }
}

@Composable
private fun Chips(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) = Chips(options, setOf(selected), onSelect)

@Composable
private fun Chips(options: List<Pair<String, String>>, selected: Set<String>, onSelect: (String) -> Unit) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (key, label) ->
                val on = key in selected
                FilterChip(
                    selected = on, onClick = { onSelect(key) }, label = { Text(label) },
                )
            }
        }
    }
}

@Composable
private fun Swatches(selected: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        SWATCHES.forEach { c ->
            val on = c == selected
            val inset by animateDpAsState(if (on) 4.dp else 0.dp, spring(dampingRatio = 0.5f, stiffness = 500f), label = "ring")
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { onSelect(c) }
                    .then(if (on) Modifier.border(2.dp, colors.onSurface, CircleShape) else Modifier)
                    .padding(inset.coerceAtLeast(0.dp)).background(Color(c), CircleShape).border(1.dp, colors.outlineVariant, CircleShape),
            )
        }
    }
}
