package com.mariomanhique.drip.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.mariomanhique.drip.ui.saveBoardImage
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.FloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.domain.GARMENT_SLOTS
import com.mariomanhique.drip.presentation.profile.ProfileViewModel
import com.mariomanhique.drip.ui.LocalBottomBarInset
import com.mariomanhique.drip.ui.LocalPhotoPicker
import com.mariomanhique.drip.ui.LocalSubjectCutter
import com.mariomanhique.drip.ui.SectionTitle
import com.mariomanhique.drip.resources.Res
import com.mariomanhique.drip.resources.closet_share_board
import com.mariomanhique.drip.resources.board_limit_reached
import com.mariomanhique.drip.resources.closet_accessory
import com.mariomanhique.drip.resources.closet_accessory_note
import com.mariomanhique.drip.resources.closet_tab_tryons
import com.mariomanhique.drip.resources.closet_boards_empty
import com.mariomanhique.drip.resources.closet_save_board
import com.mariomanhique.drip.resources.closet_reset_layout
import com.mariomanhique.drip.resources.closet_add
import com.mariomanhique.drip.resources.closet_bottom
import com.mariomanhique.drip.resources.closet_add_photo
import com.mariomanhique.drip.resources.closet_avatars
import com.mariomanhique.drip.resources.closet_generating
import com.mariomanhique.drip.resources.closet_hint2
import com.mariomanhique.drip.resources.closet_try_on
import com.mariomanhique.drip.resources.closet_try_on_fashn
import com.mariomanhique.drip.resources.closet_empty
import com.mariomanhique.drip.resources.closet_outer
import com.mariomanhique.drip.resources.closet_scanning
import com.mariomanhique.drip.resources.closet_shoes
import com.mariomanhique.drip.resources.closet_title
import com.mariomanhique.drip.resources.closet_tab_closet
import com.mariomanhique.drip.resources.closet_tab_fits
import com.mariomanhique.drip.resources.closet_save_fit
import com.mariomanhique.drip.resources.closet_saved
import com.mariomanhique.drip.resources.closet_back_collage
import com.mariomanhique.drip.resources.closet_fits_empty
import com.mariomanhique.drip.resources.closet_pick_hint
import com.mariomanhique.drip.resources.closet_top
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
private fun slotLabel(slot: String) = stringResource(
    when (slot) {
        "outer" -> Res.string.closet_outer
        "bottom" -> Res.string.closet_bottom
        "shoes" -> Res.string.closet_shoes
        "accessory" -> Res.string.closet_accessory
        else -> Res.string.closet_top
    },
)

private const val FREE_BOARD_LIMIT = 5
private const val PLUS_BOARD_LIMIT = 50

/** Scan garments (photo + automatic background removal) and preview them stacked as an invisible-body outfit. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClosetScreen(state: DripState, vm: ProfileViewModel = koinViewModel()) {
    val picker = LocalPhotoPicker.current
    val cutter = LocalSubjectCutter.current
    val scope = rememberCoroutineScope()
    var slot by remember { mutableStateOf("top") }
    var busy by remember { mutableStateOf(false) }
    var trying by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    // Accessory worn at the last try-on (result url -> accessory url) and the engine that made it.
    var lastTry by remember { mutableStateOf<Pair<String, String>?>(null) }
    var lastEngine by remember { mutableStateOf<Pair<String, String>?>(null) }
    var tab by remember { mutableStateOf("closet") }
    val pageScroll = rememberScrollState()
    val worn = remember { mutableStateMapOf<String, String>() }
    val wornUrls = GARMENT_SLOTS.associateWith { sl -> state.closet.firstOrNull { it.id == worn[sl] }?.url }
    val poses = remember { mutableStateMapOf<String, BoardPose>() }
    val boardLayer = androidx.compose.ui.graphics.rememberGraphicsLayer()
    var front by remember { mutableStateOf<String?>(null) }
    val saved = result != null && state.fits.any { it.url == result }

    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(pageScroll).padding(16.dp).padding(bottom = LocalBottomBarInset.current + 72.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionTitle(stringResource(Res.string.closet_title))

            Box(
                Modifier.fillMaxWidth().height(460.dp).clip(RoundedCornerShape(20.dp)).background(androidx.compose.ui.graphics.Color(0xFFEDEBEE))
                    .drawWithContent { boardLayer.record { this@drawWithContent.drawContent() }; drawLayer(boardLayer) }
                    .pointerInput(result) {
                        if (result == null) return@pointerInput
                        var dx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dx = 0f },
                            onHorizontalDrag = { _, d -> dx += d },
                            onDragEnd = {
                                val list = if (state.fits.any { it.url == result }) state.fits else state.boards
                                val i = list.indexOfFirst { it.url == result }
                                if (i >= 0 && kotlin.math.abs(dx) > 80f) list.getOrNull(if (dx < 0) i + 1 else i - 1)?.let { result = it.url }
                            },
                        )
                    },
            ) {
                val shown = result
                if (shown != null) coil3.compose.AsyncImage(shown, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else if (wornUrls.values.all { it == null }) Text(stringResource(Res.string.closet_pick_hint), Modifier.align(Alignment.Center).padding(24.dp), style = MaterialTheme.typography.bodyMedium)
                else OutfitCollage(wornUrls, poses, front, { front = it }, Modifier.fillMaxSize().padding(8.dp))
                if (trying) Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0x88000000)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        androidx.compose.material3.CircularProgressIndicator(color = androidx.compose.ui.graphics.Color.White)
                        Text(stringResource(Res.string.closet_generating), color = androidx.compose.ui.graphics.Color.White)
                    }
                }
                if (shown != null) {
                    val acc = lastTry?.takeIf { it.first == shown }?.second
                    if (acc != null) coil3.compose.AsyncImage(
                        acc, null,
                        Modifier.align(Alignment.BottomStart).padding(10.dp).size(96.dp).clip(RoundedCornerShape(14.dp))
                            .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f)).padding(6.dp),
                        contentScale = ContentScale.Fit,
                    )
                    val eng = lastEngine?.takeIf { it.first == shown }?.second
                    if (eng != null) Text(
                        if (eng == "fashn") "FASHN" else "Google",
                        style = MaterialTheme.typography.labelSmall,
                        color = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                            .background(androidx.compose.ui.graphics.Color(0xAA000000), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (worn.containsKey("accessory") && state.modelPhoto != null) Text(stringResource(Res.string.closet_accessory_note), style = MaterialTheme.typography.bodySmall)
            fun runTryOn(engine: String) {
                trying = true; error = null
                val acc = wornUrls["accessory"]
                vm.tryOn(worn.filterKeys { it != "accessory" }.values.toList(), engine) { url, err ->
                    trying = false
                    if (url != null) {
                        result = url
                        lastTry = acc?.let { url to it }
                        lastEngine = url to engine
                    } else if (err?.contains("limit reached", true) == true) vm.open(com.mariomanhique.drip.presentation.navigation.Screen.Paywall)
                    else error = err
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                FilterChip(selected = false, onClick = { result = null; vm.open(com.mariomanhique.drip.presentation.navigation.Screen.Avatars) }, label = { Text(stringResource(if (state.modelPhoto == null) Res.string.closet_add_photo else Res.string.closet_avatars)) }, shape = RoundedCornerShape(50), border = null)
                if (state.modelPhoto != null) FilterChip(
                    selected = true, enabled = !trying && worn.keys.any { it != "accessory" },
                    onClick = { runTryOn("google") },
                    label = { Text(stringResource(Res.string.closet_try_on)) }, shape = RoundedCornerShape(50), border = null,
                )
                if (state.modelPhoto != null) FilterChip(
                    selected = true, enabled = !trying && worn.keys.any { it == "top" || it == "bottom" || it == "outer" },
                    onClick = { runTryOn("fashn") },
                    label = { Text(stringResource(Res.string.closet_try_on_fashn)) }, shape = RoundedCornerShape(50), border = null,
                )
            }
            if (result == null && wornUrls.values.any { it != null }) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = false, onClick = {
                    scope.launch {
                        val uri = saveBoardImage(boardLayer.toImageBitmap())
                        if (uri != null) vm.open(com.mariomanhique.drip.presentation.navigation.Screen.Create(photoUri = uri)) else error = "Could not export board"
                    }
                }, label = { Text(stringResource(Res.string.closet_share_board)) }, shape = RoundedCornerShape(50), border = null)
                val boardLimitMsg = stringResource(Res.string.board_limit_reached, PLUS_BOARD_LIMIT)
                FilterChip(selected = false, onClick = {
                    val plus = state.currentUser?.premium == true
                    if (!plus && state.boards.size >= FREE_BOARD_LIMIT) { vm.open(com.mariomanhique.drip.presentation.navigation.Screen.Paywall); return@FilterChip }
                    if (plus && state.boards.size >= PLUS_BOARD_LIMIT) { error = boardLimitMsg; return@FilterChip }
                    scope.launch {
                        val uri = saveBoardImage(boardLayer.toImageBitmap())
                        if (uri != null) { vm.saveBoard(uri, encodeLayout(worn, poses)); tab = "fits" } else error = "Could not export board"
                    }
                }, label = { Text(stringResource(Res.string.closet_save_board)) }, shape = RoundedCornerShape(50), border = null)
                FilterChip(selected = false, onClick = { poses.clear() }, label = { Text(stringResource(Res.string.closet_reset_layout)) }, shape = RoundedCornerShape(50), border = null)
            }
            if (result != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.boards.none { it.url == result }) FilterChip(selected = saved, enabled = !saved, onClick = { vm.saveFit(result!!) }, label = { Text(stringResource(if (saved) Res.string.closet_saved else Res.string.closet_save_fit)) }, shape = RoundedCornerShape(50), border = null)
                FilterChip(selected = false, onClick = { result = null }, label = { Text(stringResource(Res.string.closet_back_collage)) }, shape = RoundedCornerShape(50), border = null)
            }
            Text(stringResource(Res.string.closet_hint2), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = tab == "closet", onClick = { tab = "closet" }, label = { Text(stringResource(Res.string.closet_tab_closet)) }, shape = RoundedCornerShape(50), border = null)
                FilterChip(selected = tab == "fits", onClick = { tab = "fits" }, label = { Text(stringResource(Res.string.closet_tab_fits)) }, shape = RoundedCornerShape(50), border = null)
                FilterChip(selected = tab == "tryons", onClick = { tab = "tryons" }, label = { Text(stringResource(Res.string.closet_tab_tryons)) }, shape = RoundedCornerShape(50), border = null)
            }
            if (tab == "fits" || tab == "tryons") {
                val list = if (tab == "fits") state.boards else state.fits
                if (list.isEmpty()) Text(stringResource(if (tab == "fits") Res.string.closet_boards_empty else Res.string.closet_fits_empty))
                list.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { f ->
                            Box(
                                Modifier.weight(1f).aspectRatio(0.7f).clip(RoundedCornerShape(16.dp)).background(androidx.compose.ui.graphics.Color(0xFFEDEBEE))
                                    .combinedClickable(
                                        onClick = {
                                            val restored = if (tab == "fits") decodeLayout(f.layout) else null
                                            if (restored != null) {
                                                worn.clear(); poses.clear()
                                                restored.forEach { (sl, e) -> worn[sl] = e.first; poses[sl] = e.second }
                                                result = null
                                            } else result = f.url
                                            scope.launch { pageScroll.animateScrollTo(0) }
                                        },
                                        onLongClick = { if (result == f.url) result = null; vm.removeFit(f.id) },
                                    ),
                            ) { coil3.compose.AsyncImage(f.url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        }
                        repeat(2 - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            } else {

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                GARMENT_SLOTS.forEach { s ->
                    FilterChip(selected = slot == s, onClick = { slot = s }, label = { Text(slotLabel(s)) }, shape = RoundedCornerShape(50), border = null)
                }
            }
            val items = state.closet.filter { it.slot == slot }
            if (items.isEmpty() && "closet" !in state.loaded) com.mariomanhique.drip.ui.GridSkeleton(columns = 2, rows = 2)
            else if (items.isEmpty()) Text(stringResource(Res.string.closet_empty))
            items.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { g ->
                        Box(
                            Modifier.weight(1f).height(210.dp).clip(RoundedCornerShape(16.dp))
                                .background(androidx.compose.ui.graphics.Color(0xFFF6EFE6))
                                .then(if (worn[g.slot] == g.id) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)) else Modifier)
                                .combinedClickable(
                                    onClick = {
                                        if (worn[g.slot] == g.id) worn.remove(g.slot) else { worn[g.slot] = g.id; scope.launch { pageScroll.animateScrollTo(0) } }
                                    },
                                    onLongClick = { if (worn[g.slot] == g.id) worn.remove(g.slot); vm.removeGarment(g.id) },
                                ),
                        ) {
                            // Silhouette-shaped soft shadow under the cut-out, like a product shot.
                            coil3.compose.AsyncImage(
                                g.url, null,
                                Modifier.fillMaxSize().padding(18.dp).offset(y = 6.dp).blur(8.dp).graphicsLayer { alpha = 0.25f },
                                contentScale = ContentScale.Fit,
                                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(androidx.compose.ui.graphics.Color.Black),
                            )
                            coil3.compose.AsyncImage(g.url, null, Modifier.fillMaxSize().padding(18.dp), contentScale = ContentScale.Fit)
                            Text(
                                slotLabel(g.slot).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                                    .background(androidx.compose.ui.graphics.Color(0xFF4A3F4F), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    repeat(2 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
            }
            if (busy) Text(stringResource(Res.string.closet_scanning))
        }
        FloatingActionButton(
            onClick = {
                if (busy) return@FloatingActionButton
                picker.pick { uri ->
                    if (uri == null) return@pick
                    scope.launch {
                        busy = true
                        val cut = cutter?.cutOut(uri) ?: uri
                        vm.addGarment(cut, slot) { busy = false }
                    }
                }
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).padding(bottom = LocalBottomBarInset.current),
        ) { Text("+", style = MaterialTheme.typography.titleLarge) }
    }
}

private fun encodeLayout(worn: Map<String, String>, poses: Map<String, BoardPose>): String = kotlinx.serialization.json.buildJsonObject {
    worn.forEach { (sl, id) ->
        val p = poses[sl] ?: BoardPose()
        put(sl, kotlinx.serialization.json.buildJsonObject {
            put("g", kotlinx.serialization.json.JsonPrimitive(id)); put("x", kotlinx.serialization.json.JsonPrimitive(p.offX)); put("y", kotlinx.serialization.json.JsonPrimitive(p.offY))
            put("s", kotlinx.serialization.json.JsonPrimitive(p.scale)); put("r", kotlinx.serialization.json.JsonPrimitive(p.rot))
        })
    }
}.toString()

private fun decodeLayout(raw: String?): Map<String, Pair<String, BoardPose>>? = runCatching {
    val o = kotlinx.serialization.json.Json.parseToJsonElement(raw ?: return null) as kotlinx.serialization.json.JsonObject
    o.mapValues { (_, v) ->
        val e = v as kotlinx.serialization.json.JsonObject
        fun f(k: String) = (e[k] as kotlinx.serialization.json.JsonPrimitive).content.toFloat()
        (e["g"] as kotlinx.serialization.json.JsonPrimitive).content to BoardPose(f("x"), f("y"), f("s"), f("r"))
    }
}.getOrNull()?.takeIf { it.isNotEmpty() }

class BoardPose(offX: Float = 0f, offY: Float = 0f, scale: Float = 1f, rot: Float = 0f) {
    var offX by mutableStateOf(offX)
    var offY by mutableStateOf(offY)
    var scale by mutableStateOf(scale)
    var rot by mutableStateOf(rot)
}

/** Alta-style collage: garments start scattered with a slight tilt; drag, pinch and rotate to rearrange. */
@Composable
private fun OutfitCollage(urls: Map<String, String?>, poses: MutableMap<String, BoardPose>, front: String?, onFront: (String) -> Unit, modifier: Modifier = Modifier) {
    // slot -> (x, y, width, height) as fractions of the canvas, plus tilt in degrees.
    // Top and bottom share one centre axis so they line up like a flat-lay; outer goes beside them.
    val hasOuter = urls["outer"] != null
    val cx = if (hasOuter) 0.60f else 0.38f
    val layout = mapOf(
        "outer" to listOf(0.02f, 0.04f, 0.38f, 0.50f, -4f),
        "top" to listOf(cx - 0.25f, 0.02f, 0.50f, 0.44f, 0f),
        "bottom" to listOf(cx - 0.20f, 0.46f, 0.40f, 0.52f, 0f),
        "shoes" to listOf(0.62f, 0.66f, 0.36f, 0.30f, 6f),
        "accessory" to listOf(0.02f, 0.70f, 0.26f, 0.24f, -5f),
    )
    BoxWithConstraints(modifier) {
        (GARMENT_SLOTS.filter { it != front } + listOfNotNull(front)).forEach { sl ->
            val url = urls[sl] ?: return@forEach
            val l = layout.getValue(sl)
            val pose = poses.getOrPut(sl) { BoardPose(rot = l[4]) }
            Box(
                Modifier.offset(maxWidth * l[0], maxHeight * l[1]).size(maxWidth * l[2], maxHeight * l[3])
                    .graphicsLayer { translationX = pose.offX; translationY = pose.offY; scaleX = pose.scale; scaleY = pose.scale; rotationZ = pose.rot }
                    .pointerInput(sl) {
                        detectTransformGestures { _, pan, zoom, rotation ->
                            onFront(sl)
                            pose.offX += pan.x * pose.scale; pose.offY += pan.y * pose.scale
                            pose.scale = (pose.scale * zoom).coerceIn(0.3f, 3f)
                            pose.rot += rotation
                        }
                    },
            ) {
                coil3.compose.AsyncImage(
                    url, null,
                    Modifier.fillMaxSize().offset(y = 6.dp).blur(8.dp).graphicsLayer { alpha = 0.25f },
                    contentScale = ContentScale.Fit,
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(androidx.compose.ui.graphics.Color.Black),
                )
                coil3.compose.AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
    }
}