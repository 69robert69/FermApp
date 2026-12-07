package ro.fermapp.app.platform

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.areAnyPressed
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.draw.shadow
import kotlinx.coroutines.Job
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import io.ktor.client.request.header
import io.ktor.client.statement.readRawBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.jetbrains.skia.Image
import ro.fermapp.domain.Position
import ro.fermapp.app.presentation.radial.RadialController
import java.io.File
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

/*
 * The desktop map: Esri World Imagery tiles with Esri's place labels on top (the same hybrid view
 * as Google Maps on Android), drawn on a Canvas in Web Mercator. Positions are kept as normalised
 * world coordinates (0..1 on both axes); one world is 256 dp wide at zoom 0, as in Google Maps.
 * World coordinates are doubles: at zoom 19 the world is hundreds of millions of pixels wide, more
 * than a float can place to the pixel, so only on-screen positions are floats.
 */

private const val TILE_DP = 256f
private const val MIN_ZOOM = 2f
private const val MAX_ZOOM = 19f
private const val SLOP_DP = 6f
private const val MAX_LAT = 85.05112878

/** A point in normalised world coordinates, in double precision. */
private data class WorldPoint(val x: Double, val y: Double) {
    operator fun plus(other: WorldPoint) = WorldPoint(x + other.x, y + other.y)
    operator fun minus(other: WorldPoint) = WorldPoint(x - other.x, y - other.y)
}

private fun Position.toWorld(): WorldPoint {
    val lat = lat.coerceIn(-MAX_LAT, MAX_LAT) * PI / 180
    val x = (lng + 180) / 360
    val y = (1 - ln(tan(lat) + 1 / cos(lat)) / PI) / 2
    return WorldPoint(x, y)
}

private fun WorldPoint.toPosition(): Position {
    val lng = x * 360.0 - 180
    val lat = atan(sinh(PI * (1 - 2 * y))) * 180 / PI
    return Position(lng, lat)
}

/**
 * One raster layer of the map. [address] gives a tile's URL, or null when it cannot be had yet
 * (no Google session). Only layers whose terms allow it are kept on disk.
 */
private class TileLayer(
    val folder: String,
    val cacheOnDisk: Boolean,
    /** The deepest zoom the provider has imagery for; closer than that, its tiles are enlarged. */
    val maxZoom: Int,
    val address: suspend (z: Int, x: Int, y: Int) -> String?,
)

private const val ESRI = "https://server.arcgisonline.com/ArcGIS/rest/services"

// Esri has imagery to zoom 18 over Romanian farmland; at 19 it serves a "Map data not yet available" tile.
private val ESRI_IMAGERY = TileLayer("imagery", cacheOnDisk = true, maxZoom = 18) { z, x, y -> "$ESRI/World_Imagery/MapServer/tile/$z/$y/$x" }
private val ESRI_LABELS = TileLayer("labels", cacheOnDisk = true, maxZoom = 18) { z, x, y -> "$ESRI/Reference/World_Boundaries_and_Places/MapServer/tile/$z/$y/$x" }

/** Google's satellite imagery with roads and labels drawn in: the hybrid view of the Android app. */
private val GOOGLE_HYBRID = TileLayer("google", cacheOnDisk = false, maxZoom = 20) { z, x, y ->
    GoogleTiles.session()?.let { "https://tile.googleapis.com/v1/2dtiles/$z/$x/$y?session=$it&key=${GoogleTiles.key}" }
}

/**
 * Google Map Tiles API. A session (valid for about two weeks) fixes what the tiles show; the
 * viewport call returns the imagery credits Google requires next to its logo. When Google
 * refuses the key (not enabled, restricted to Android, no billing), [usable] turns false and the
 * map falls back to Esri for the rest of the run.
 */
private object GoogleTiles {
    val key: String = desktopMapsKey
    private val mutex = Mutex()
    private var token: String? = null
    private var expiresAt = 0L

    var usable by mutableStateOf(key.isNotBlank())
        private set
    var credits by mutableStateOf("")
        private set

    suspend fun session(): String? = mutex.withLock {
        if (!usable) return null
        token?.takeIf { System.currentTimeMillis() < expiresAt }?.let { return it }
        val response = runCatching {
            Tiles.client.post("https://tile.googleapis.com/v1/createSession?key=$key") {
                contentType(ContentType.Application.Json)
                setBody("""{"mapType":"satellite","language":"en-US","region":"RO","layerTypes":["layerRoadmap"]}""")
            }
        }.getOrNull() ?: return null // Offline: try again with the next tile.
        if (!response.status.isSuccess()) {
            if (response.status.value in 400..499) usable = false
            return null
        }
        val body = Json.parseToJsonElement(response.bodyAsText()).jsonObject
        token = body["session"]?.jsonPrimitive?.content
        val expiry = body["expiry"]?.jsonPrimitive?.content?.toLongOrNull()?.times(1000) ?: (System.currentTimeMillis() + 3_600_000)
        expiresAt = expiry - 60_000
        token
    }

    /** Asks Google whose imagery covers the visible area, for the credit line. */
    suspend fun refreshCredits(zoom: Int, north: Double, south: Double, east: Double, west: Double) {
        val session = session() ?: return
        val text = runCatching {
            val response = Tiles.client.get(
                "https://tile.googleapis.com/tile/v1/viewport?session=$session&key=$key&zoom=$zoom&north=$north&south=$south&east=$east&west=$west",
            )
            if (!response.status.isSuccess()) return
            Json.parseToJsonElement(response.bodyAsText()).jsonObject["copyright"]?.jsonPrimitive?.content
        }.getOrNull()
        if (text != null) credits = text
    }
}

/**
 * Tiles in memory (the most recent few hundred), on disk under the app's data folder where
 * allowed, and from the network with at most six downloads at a time. [version] changes when a
 * tile arrives, so the map redraws. A tile that failed is tried again after half a minute.
 */
private object Tiles {
    val client = HttpClient(OkHttp)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloads = Semaphore(6)
    private val memory = object : LinkedHashMap<String, ImageBitmap>(512, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 400
    }
    private val pending = HashSet<String>()
    private val failedAt = HashMap<String, Long>()
    val version = mutableIntStateOf(0)

    private fun key(layer: TileLayer, z: Int, x: Int, y: Int) = "${layer.folder}/$z/$x/$y"

    /** The tile if it is in memory; otherwise null, and it is fetched in the background once. */
    fun get(layer: TileLayer, z: Int, x: Int, y: Int, request: Boolean = true): ImageBitmap? {
        val key = key(layer, z, x, y)
        synchronized(this) {
            memory[key]?.let { return it }
            if (!request || key in pending) return null
            val failed = failedAt[key]
            if (failed != null && System.currentTimeMillis() - failed < 30_000) return null
            pending += key
        }
        scope.launch {
            val image = runCatching { load(layer, z, x, y, key) }.getOrNull()
            synchronized(this@Tiles) {
                pending -= key
                if (image != null) {
                    memory[key] = image
                    failedAt -= key
                } else {
                    failedAt[key] = System.currentTimeMillis()
                }
            }
            if (image != null) version.intValue++
        }
        return null
    }

    private suspend fun load(layer: TileLayer, z: Int, x: Int, y: Int, key: String): ImageBitmap? {
        val file = File(appDataDir.toString(), "tiles/$key")
        val bytes = if (layer.cacheOnDisk && file.isFile) {
            file.readBytes()
        } else {
            val url = layer.address(z, x, y) ?: return null
            downloads.withPermit {
                val response = client.get(url) { header("User-Agent", "FermApp-desktop/1.0") }
                if (!response.status.isSuccess()) return null
                response.readRawBytes().also { data ->
                    if (layer.cacheOnDisk) {
                        file.parentFile.mkdirs()
                        file.writeBytes(data)
                    }
                }
            }
        }
        return Image.makeFromEncoded(bytes).toComposeImageBitmap()
    }
}

private fun ringPath(rings: List<List<Offset>>): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    rings.forEach { ring ->
        ring.forEachIndexed { index, point -> if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }
        close()
    }
}

/** Even-odd test of a screen point against a polygon's rings (holes excluded). */
private fun contains(rings: List<List<Offset>>, point: Offset): Boolean {
    var inside = false
    rings.forEach { ring ->
        var j = ring.lastIndex
        for (i in ring.indices) {
            val a = ring[i]
            val b = ring[j]
            if ((a.y > point.y) != (b.y > point.y) && point.x < (b.x - a.x) * (point.y - a.y) / (b.y - a.y) + a.x) inside = !inside
            j = i
        }
    }
    return inside
}

@OptIn(ExperimentalComposeUiApi::class, FlowPreview::class)
@Composable
actual fun FieldMap(
    modifier: Modifier,
    camera: MapCamera,
    polygons: List<MapPolygon>,
    markers: List<MapMarker>,
    lines: List<MapLine>,
    onTap: ((Position) -> Unit)?,
    onPolygonTap: ((String) -> Unit)?,
    fitTo: List<Position>?,
    pressHandler: MapPressHandler?,
    gesturesEnabled: Boolean,
) {
    val density = LocalDensity.current.density
    var center by remember { mutableStateOf(camera.center.toWorld()) }
    var zoom by remember { mutableStateOf(camera.zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    // World width in pixels at the current zoom, and the conversions between world and screen.
    fun worldPx(z: Float = zoom): Double = TILE_DP * density * 2.0.pow(z.toDouble())
    fun toScreen(world: WorldPoint): Offset {
        val scale = worldPx()
        return Offset(((world.x - center.x) * scale + size.width / 2.0).toFloat(), ((world.y - center.y) * scale + size.height / 2.0).toFloat())
    }
    /** A screen distance from the map's centre, as a world distance at zoom [z]. */
    fun screenToWorld(fromCenter: Offset, z: Float = zoom): WorldPoint {
        val scale = worldPx(z)
        return WorldPoint(fromCenter.x / scale, fromCenter.y / scale)
    }
    fun toWorld(screen: Offset): WorldPoint = center + screenToWorld(screen - Offset(size.width / 2f, size.height / 2f))

    fun clampCenter(c: WorldPoint) = WorldPoint(c.x.coerceIn(0.0, 1.0), c.y.coerceIn(0.0, 1.0))
    fun panBy(delta: Offset) {
        center = clampCenter(center - screenToWorld(delta))
    }

    /** Zooms while keeping the place under [anchor] (a screen point) where it is. */
    fun zoomAround(anchor: Offset, target: Float) {
        val next = target.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val fromCenter = anchor - Offset(size.width / 2f, size.height / 2f)
        val fixed = center + screenToWorld(fromCenter)
        zoom = next
        center = clampCenter(fixed - screenToWorld(fromCenter, next))
    }

    // Frames the given points, as Google Maps does with a 120 px padding.
    val ready = size.width > 0 && size.height > 0
    LaunchedEffect(fitTo, ready) {
        val points = fitTo?.takeIf { it.isNotEmpty() && ready } ?: return@LaunchedEffect
        val world = points.map { it.toWorld() }
        val minX = world.minOf { it.x }
        val maxX = world.maxOf { it.x }
        val minY = world.minOf { it.y }
        val maxY = world.maxOf { it.y }
        val pad = 60 * density
        val spanX = max(maxX - minX, 1e-9)
        val spanY = max(maxY - minY, 1e-9)
        val zx = log2(max(size.width - 2 * pad, 1f) / (spanX * TILE_DP * density))
        val zy = log2(max(size.height - 2 * pad, 1f) / (spanY * TILE_DP * density))
        zoom = min(min(zx, zy), 18.0).toFloat().coerceIn(MIN_ZOOM, MAX_ZOOM)
        center = WorldPoint((minX + maxX) / 2, (minY + maxY) / 2)
    }

    // Google's credits depend on the visible area: ask again once the map has stopped moving.
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        snapshotFlow { Triple(center, zoom, GoogleTiles.usable) }
            .debounce(600)
            .collect { (c, z, google) ->
                if (!google) return@collect
                val half = screenToWorld(Offset(size.width / 2f, size.height / 2f), z)
                val northWest = (c - half).toPosition()
                val southEast = (c + half).toPosition()
                GoogleTiles.refreshCredits(floor(z).toInt(), northWest.lat, southEast.lat, southEast.lng, northWest.lng)
            }
    }

    val handler by rememberUpdatedState(pressHandler)
    val tap by rememberUpdatedState(onTap)
    val polygonTap by rememberUpdatedState(onPolygonTap)
    val shapes by rememberUpdatedState(polygons)
    val enabled by rememberUpdatedState(gesturesEnabled)

    // Esc closes the parcel wheel, as a click outside it does.
    val wheel = pressHandler as? RadialController
    OnEscape(enabled = wheel?.isOpen == true) { wheel?.close() }

    fun screenRings(polygon: MapPolygon) = polygon.rings.map { ring -> ring.map { toScreen(it.toWorld()) } }

    // Zoom glides to its target; wheel notches that arrive during a glide add to the same target.
    val scope = rememberCoroutineScope()
    val input = remember { MapInput() }
    fun zoomBase() = if (input.glide?.isActive == true) input.target else zoom
    fun animateZoom(anchor: Offset, target: Float) {
        val goal = target.coerceIn(MIN_ZOOM, MAX_ZOOM)
        input.target = goal
        input.glide?.cancel()
        input.glide = scope.launch {
            animate(zoom, goal, animationSpec = tween(240, easing = FastOutSlowInEasing)) { value, _ -> zoomAround(anchor, value) }
        }
    }

    // The parcel under the mouse: highlighted, named in a tooltip and shown with a hand cursor.
    var hoverAt by remember { mutableStateOf<Offset?>(null) }
    var hoveredId by remember { mutableStateOf<String?>(null) }
    fun parcelAt(point: Offset): MapPolygon? = shapes.lastOrNull { it.label != null && contains(screenRings(it), point) }

    /** A left click: the topmost polygon takes it, otherwise the map; a quick second click on the bare map zooms in. */
    fun click(at: Offset, time: Long) {
        val hit = if (polygonTap != null) shapes.lastOrNull { contains(screenRings(it), at) } else null
        if (hit != null) {
            input.lastClick = null
            polygonTap?.invoke(hit.id)
            return
        }
        val previous = input.lastClick
        if (tap == null && previous != null && time - previous.second < 350 && (at - previous.first).getDistance() < 12 * density) {
            input.lastClick = null
            if (enabled) animateZoom(at, zoomBase() + 1)
            return
        }
        input.lastClick = at to time
        tap?.invoke(toWorld(at).toPosition())
    }

    Box(
        modifier.clipToBounds().background(Color(0xFF1B2A22))
            .onSizeChanged { size = it }
            .pointerHoverIcon(if (hoveredId != null) PointerIcon.Hand else PointerIcon.Default)
            .onPointerEvent(PointerEventType.Scroll) { event ->
                if (!enabled) return@onPointerEvent
                val change = event.changes.first()
                animateZoom(change.position, zoomBase() - change.scrollDelta.y * 0.5f)
                change.consume()
            }
            .onPointerEvent(PointerEventType.Move) { event ->
                val at = event.changes.first().position
                // No tooltip while a button is held (panning, or the wheel being steered).
                val idle = !event.buttons.areAnyPressed && (polygonTap != null || handler != null)
                hoverAt = at
                hoveredId = if (idle) parcelAt(at)?.id else null
            }
            .onPointerEvent(PointerEventType.Exit) {
                hoverAt = null
                hoveredId = null
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    // Any mouse button: awaitFirstDown would let only the primary one through.
                    var press: PointerEvent
                    do {
                        press = awaitPointerEvent()
                    } while (press.type != PointerEventType.Press)
                    val down = press.changes.firstOrNull { it.pressed } ?: return@awaitEachGesture
                    val start = down.position
                    // Right click opens the parcel wheel at once; dragging with the button held picks a slice,
                    // releasing in the middle leaves the wheel open for a left click.
                    if (press.buttons.isSecondaryPressed) {
                        val wheel = handler ?: return@awaitEachGesture
                        hoveredId = null
                        down.consume()
                        wheel.onLongPress(toWorld(start).toPosition(), start.x / density, start.y / density)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            event.changes.forEach { it.consume() }
                            if (change == null || !change.pressed || !event.buttons.isSecondaryPressed) break
                            wheel.onDrag(change.position.x / density, change.position.y / density)
                        }
                        wheel.onRelease()
                        return@awaitEachGesture
                    }
                    if (!press.buttons.isPrimaryPressed) return@awaitEachGesture
                    // Left button: a move beyond the slop pans the map, a release before it is a click.
                    val slop = SLOP_DP * density
                    var panning = false
                    var last = start
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (!panning) click(start, change.uptimeMillis)
                            break
                        }
                        if (!panning && (change.position - start).getDistance() > slop) panning = true
                        if (panning) {
                            if (enabled) panBy(change.position - last)
                            last = change.position
                            change.consume()
                        }
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            Tiles.version.intValue // Redraws when a tile arrives.
            if (GoogleTiles.usable) {
                drawTiles(GOOGLE_HYBRID, center, zoom, density)
            } else {
                drawTiles(ESRI_IMAGERY, center, zoom, density)
                drawTiles(ESRI_LABELS, center, zoom, density)
            }
            polygons.forEach { polygon ->
                val path = ringPath(polygon.rings.map { ring -> ring.map { toScreen(it.toWorld()) } })
                drawPath(path, Color(polygon.fill.toInt()))
                drawPath(path, Color(polygon.stroke.toInt()), style = Stroke(width = 2.5f * density, join = StrokeJoin.Round))
                if (polygon.id == hoveredId) drawPath(path, Color.White, style = Stroke(width = 3.5f * density, join = StrokeJoin.Round))
            }
            lines.forEach { line ->
                if (line.points.size < 2) return@forEach
                val path = Path().apply {
                    line.points.forEachIndexed { index, position ->
                        val p = toScreen(position.toWorld())
                        if (index == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                }
                drawPath(path, Color(line.color.toInt()), style = Stroke(width = line.widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            markers.forEach { marker -> drawMarker(toScreen(marker.position.toWorld()), Color(marker.color.toInt()), marker.rotationDeg, density) }
        }

        // Zoom buttons, since a mouse without a wheel or a touchpad without pinch has no other way.
        if (gesturesEnabled) {
            Column(
                Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ZoomButton(Icons.Outlined.Add, "Zoom in") { animateZoom(Offset(size.width / 2f, size.height / 2f), floor(zoomBase()) + 1) }
                ZoomButton(Icons.Outlined.Remove, "Zoom out") { animateZoom(Offset(size.width / 2f, size.height / 2f), floor(zoomBase() - 0.01f)) }
            }
        }

        // The hovered parcel's name next to the pointer, with the hint that a right click opens its actions.
        val tip = hoveredId?.let { id -> polygons.firstOrNull { it.id == id }?.label }
        val tipAt = hoverAt
        if (tip != null && tipAt != null) {
            Column(
                // Below and right of the pointer; flipped to the left or above where it would leave the map.
                Modifier.layout { measurable, constraints ->
                    val tooltip = measurable.measure(Constraints())
                    val gap = (14 * density).toInt()
                    val right = tipAt.x.toInt() + gap
                    val below = tipAt.y.toInt() + gap
                    val x = if (right + tooltip.width > constraints.maxWidth) tipAt.x.toInt() - gap - tooltip.width else right
                    val y = if (below + tooltip.height > constraints.maxHeight) tipAt.y.toInt() - gap - tooltip.height else below
                    layout(tooltip.width, tooltip.height) { tooltip.place(x.coerceAtLeast(0), y.coerceAtLeast(0)) }
                }
                    .shadow(6.dp, RoundedCornerShape(10.dp))
                    .background(Color.White, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(tip, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF04303B))
                if (pressHandler != null) Text("Right-click for actions", fontSize = 11.sp, color = Color(0xFF5B6B6E))
            }
        }
        // Both providers ask for their credit on the map: Google its name and the imagery sources
        // of the visible area, Esri its imagery partners.
        if (GoogleTiles.usable) {
            // Kept to the left part of the map, so the credits wrap instead of running under the floating button.
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(0.58f).padding(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Google", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color.White, style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 3f)))
                if (GoogleTiles.credits.isNotBlank()) {
                    Text(
                        GoogleTiles.credits,
                        fontSize = 10.sp,
                        color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        } else {
            Text(
                "Imagery © Esri, Maxar, Earthstar Geographics",
                fontSize = 10.sp,
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                    .clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun ZoomButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Color.White).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = Color(0xFF04303B)) }
}

/**
 * The visible tiles of one layer at the nearest whole zoom, scaled to the fractional zoom. A tile
 * that has not arrived yet is stood in for by the part of a lower-zoom tile that covers it.
 */
private fun DrawScope.drawTiles(layer: TileLayer, center: WorldPoint, zoom: Float, density: Float) {
    // Tiles are fetched at the screen's real resolution: on a 150 % display one zoom level deeper
    // than the map's zoom, so a tile pixel lands on a physical pixel instead of being stretched.
    // Past the layer's deepest zoom, its last tiles are enlarged.
    val effective = zoom + log2(density).toDouble()
    val z = floor(effective).toInt().coerceIn(0, layer.maxZoom)
    val count = 1 shl z
    val tilePx = TILE_DP * 2.0.pow(effective - z)
    val worldPx = tilePx * count
    val originX = size.width / 2.0 - center.x * worldPx
    val originY = size.height / 2.0 - center.y * worldPx
    val firstX = floor(-originX / tilePx).toInt()
    val lastX = floor((size.width - originX) / tilePx).toInt()
    val firstY = max(0, floor(-originY / tilePx).toInt())
    val lastY = min(count - 1, floor((size.height - originY) / tilePx).toInt())
    for (ty in firstY..lastY) {
        for (tx in firstX..lastX) {
            val wrapped = ((tx % count) + count) % count
            val left = originX + tx * tilePx
            val top = originY + ty * tilePx
            val dstOffset = IntOffset(floor(left).toInt(), floor(top).toInt())
            // One pixel of overlap hides the seam that filtering leaves where two scaled tiles meet.
            val dstSize = IntSize((floor(left + tilePx) - floor(left)).toInt() + 1, (floor(top + tilePx) - floor(top)).toInt() + 1)
            val image = Tiles.get(layer, z, wrapped, ty)
            if (image != null) {
                drawImage(image, dstOffset = dstOffset, dstSize = dstSize)
                continue
            }
            // Up to four levels up, the parent that is already loaded, cropped to this tile's quarter.
            for (up in 1..4) {
                val pz = z - up
                if (pz < 0) break
                val parent = Tiles.get(layer, pz, wrapped shr up, ty shr up, request = false) ?: continue
                val part = 256 shr up
                val srcOffset = IntOffset((wrapped and ((1 shl up) - 1)) * part, (ty and ((1 shl up) - 1)) * part)
                drawImage(parent, srcOffset = srcOffset, srcSize = IntSize(part, part), dstOffset = dstOffset, dstSize = dstSize)
                break
            }
        }
    }
}

/** A machine or a vertex: a coloured dot with a white ring, and a heading notch when it is turned. */
private fun DrawScope.drawMarker(at: Offset, color: Color, rotationDeg: Float, density: Float) {
    if (rotationDeg != 0f) {
        rotate(rotationDeg, pivot = at) {
            val tip = Path().apply {
                moveTo(at.x, at.y - 14 * density)
                lineTo(at.x - 5 * density, at.y - 6 * density)
                lineTo(at.x + 5 * density, at.y - 6 * density)
                close()
            }
            drawPath(tip, color)
        }
    }
    drawCircle(Color.Black.copy(alpha = 0.25f), radius = 9 * density, center = at + Offset(0f, 1.5f * density))
    drawCircle(Color.White, radius = 8 * density, center = at)
    drawCircle(color, radius = 5.5f * density, center = at)
}

/** Mouse state that outlives a gesture: the running zoom glide and its goal, and the last click for double clicks. */
private class MapInput {
    var glide: Job? = null
    var target = 0f
    var lastClick: Pair<Offset, Long>? = null
}
