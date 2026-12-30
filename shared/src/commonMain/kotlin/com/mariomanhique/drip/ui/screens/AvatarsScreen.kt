package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.mariomanhique.drip.domain.DripState
import com.mariomanhique.drip.presentation.profile.ProfileViewModel
import com.mariomanhique.drip.resources.Res
import com.mariomanhique.drip.resources.avatars_add
import com.mariomanhique.drip.resources.avatars_empty
import com.mariomanhique.drip.resources.avatars_hint
import com.mariomanhique.drip.resources.avatars_scanning
import com.mariomanhique.drip.resources.avatars_title
import com.mariomanhique.drip.resources.avatars_take
import com.mariomanhique.drip.resources.avatars_checking
import com.mariomanhique.drip.resources.avatars_tips_title
import com.mariomanhique.drip.resources.avatars_tip_full
import com.mariomanhique.drip.resources.avatars_tip_front
import com.mariomanhique.drip.resources.avatars_tip_light
import com.mariomanhique.drip.resources.avatars_tip_fitted
import com.mariomanhique.drip.resources.avatars_tip_hair
import com.mariomanhique.drip.resources.avatars_example_good
import com.mariomanhique.drip.resources.avatars_example_bad
import com.mariomanhique.drip.resources.avatars_example_desc
import com.mariomanhique.drip.resources.avatars_issue_title
import com.mariomanhique.drip.resources.avatars_issue_no_person
import com.mariomanhique.drip.resources.avatars_issue_multiple
import com.mariomanhique.drip.resources.avatars_issue_full_body
import com.mariomanhique.drip.resources.avatars_issue_facing
import com.mariomanhique.drip.resources.avatars_issue_far
import com.mariomanhique.drip.resources.avatars_issue_dark
import com.mariomanhique.drip.resources.avatars_retake
import com.mariomanhique.drip.resources.avatars_use_anyway
import com.mariomanhique.drip.domain.AvatarIssue
import com.mariomanhique.drip.domain.AvatarScan
import com.mariomanhique.drip.ui.LocalAvatarChecker
import com.mariomanhique.drip.ui.LocalBottomBarInset
import com.mariomanhique.drip.ui.LocalPhotoPicker
import com.mariomanhique.drip.ui.LocalSubjectCutter
import com.mariomanhique.drip.ui.SectionTitle
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Manage the full-body photos (background removed) used for virtual try-on. Tap to use, long-press to delete. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AvatarsScreen(state: DripState, vm: ProfileViewModel = koinViewModel()) {
    val picker = LocalPhotoPicker.current
    val cutter = LocalSubjectCutter.current
    val checker = LocalAvatarChecker.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<StringResource?>(null) }
    // A checked photo with problems, waiting for the user to retake or keep it.
    var pending by remember { mutableStateOf<Pair<String, AvatarScan>?>(null) }

    fun upload(uri: String, originalFace: com.mariomanhique.drip.domain.HeadBox?) = scope.launch {
        busy = Res.string.avatars_scanning
        val cut = cutter?.cutOut(uri)
        // The cut-out can be cropped, so find the face again in the image that is actually uploaded.
        val face = if (cut != null) checker?.check(cut)?.face else originalFace
        vm.addAvatar(cut ?: uri, face) { busy = null }
    }

    fun handle(uri: String?) {
        if (uri == null) return
        scope.launch {
            busy = Res.string.avatars_checking
            val scan = checker?.check(uri)
            busy = null
            if (scan == null || scan.issues.isEmpty()) upload(uri, scan?.face) else pending = uri to scan
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = LocalBottomBarInset.current + 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionTitle(stringResource(Res.string.avatars_title))
        Text(stringResource(Res.string.avatars_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(Res.string.avatars_tips_title), style = MaterialTheme.typography.titleSmall)
            listOf(Res.string.avatars_tip_full, Res.string.avatars_tip_front, Res.string.avatars_tip_light, Res.string.avatars_tip_fitted, Res.string.avatars_tip_hair).forEach {
                Text("• " + stringResource(it), style = MaterialTheme.typography.bodySmall)
            }
            AvatarExample()
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = true, enabled = busy == null,
                onClick = { picker.capture(::handle) },
                label = { Text(stringResource(busy ?: Res.string.avatars_take)) },
                shape = RoundedCornerShape(50), border = null,
            )
            FilterChip(
                selected = false, enabled = busy == null,
                onClick = { picker.pick(::handle) },
                label = { Text(stringResource(Res.string.avatars_add)) },
                shape = RoundedCornerShape(50), border = null,
            )
        }
        if (state.avatars.isEmpty()) Text(stringResource(Res.string.avatars_empty), style = MaterialTheme.typography.bodyMedium)
        state.avatars.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { a ->
                    val active = state.modelPhoto == a.url || (state.modelPhoto != null && state.modelPhoto.substringBefore('?') == a.url.substringBefore('?'))
                    Box(
                        Modifier.weight(1f).aspectRatio(0.6f).clip(RoundedCornerShape(16.dp)).background(androidx.compose.ui.graphics.Color(0xFFEDEBEE))
                            .then(if (active) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)) else Modifier)
                            .combinedClickable(onClick = { vm.selectAvatar(a) }, onLongClick = { vm.removeAvatar(a.id, active) }),
                    ) { coil3.compose.AsyncImage(a.url, null, Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit) }
                }
                repeat(2 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }

    pending?.let { (uri, scan) ->
        com.mariomanhique.drip.ui.DripAlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(Res.string.avatars_issue_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    scan.issues.forEach { Text("• " + stringResource(it.message()), style = MaterialTheme.typography.bodyMedium) }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton({ pending = null; picker.capture(::handle) }) { Text(stringResource(Res.string.avatars_retake)) }
            },
            dismissButton = {
                if (!scan.blocking) androidx.compose.material3.TextButton({ pending = null; upload(uri, scan.face) }) { Text(stringResource(Res.string.avatars_use_anyway)) }
            },
        )
    }
}

private fun AvatarIssue.message(): StringResource = when (this) {
    AvatarIssue.NO_PERSON -> Res.string.avatars_issue_no_person
    AvatarIssue.MULTIPLE_PEOPLE -> Res.string.avatars_issue_multiple
    AvatarIssue.NOT_FULL_BODY -> Res.string.avatars_issue_full_body
    AvatarIssue.NOT_FACING_CAMERA -> Res.string.avatars_issue_facing
    AvatarIssue.TOO_FAR -> Res.string.avatars_issue_far
    AvatarIssue.TOO_DARK -> Res.string.avatars_issue_dark
}

/** Side-by-side drawing: a good avatar photo (fitted plain clothes, arms out) and a bad one (baggy hoodie with logo). */
@Composable
private fun AvatarExample() {
    val desc = stringResource(Res.string.avatars_example_desc)
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).semantics { contentDescription = desc },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ExampleCard(true, stringResource(Res.string.avatars_example_good), Modifier.weight(1f))
        ExampleCard(false, stringResource(Res.string.avatars_example_bad), Modifier.weight(1f))
    }
}

@Composable
private fun ExampleCard(good: Boolean, label: String, modifier: Modifier) {
    val accent = if (good) Color(0xFF2E9E5B) else Color(0xFFD64545)
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).border(2.dp, accent, RoundedCornerShape(12.dp)).background(Color(0xFFF7F7F7)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().height(150.dp)) { drawFigure(good) }
        Text((if (good) "✓ " else "✗ ") + label, color = accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

private fun DrawScope.drawFigure(good: Boolean) {
    val u = size.height / 30f
    val cx = size.width / 2f
    val skin = Color(0xFFE2B58F)
    val hair = Color(0xFF3B2A20)
    val shoe = Color(0xFF333333)
    // Head and hair.
    if (good) {
        drawCircle(hair, u * 2.3f, Offset(cx, u * 3.6f))
        drawCircle(hair, u * 1.0f, Offset(cx, u * 1.0f)) // bun: hair tied back
    } else {
        drawRoundRect(hair, Offset(cx - u * 2.6f, u * 1.2f), Size(u * 5.2f, u * 6.5f), CornerRadius(u * 2.4f))
    }
    drawCircle(skin, u * 2f, Offset(cx, u * 4f))
    drawRect(skin, Offset(cx - u * 0.6f, u * 5.8f), Size(u * 1.2f, u * 1.2f))
    if (good) {
        val top = Color(0xFF9AA0A6)
        val legs = Color(0xFF5F6368)
        // Arms slightly away from the body.
        drawLine(skin, Offset(cx - u * 3f, u * 8f), Offset(cx - u * 5.5f, u * 15f), u * 1.1f)
        drawLine(skin, Offset(cx + u * 3f, u * 8f), Offset(cx + u * 5.5f, u * 15f), u * 1.1f)
        drawRoundRect(top, Offset(cx - u * 3.2f, u * 7f), Size(u * 6.4f, u * 8f), CornerRadius(u))
        drawRect(legs, Offset(cx - u * 2.8f, u * 15f), Size(u * 2.5f, u * 11.5f))
        drawRect(legs, Offset(cx + u * 0.3f, u * 15f), Size(u * 2.5f, u * 11.5f))
    } else {
        val hoodie = Color(0xFF2F5FA8)
        val jeans = Color(0xFF6A8CC7)
        // Arms down against a baggy hoodie.
        drawRoundRect(hoodie, Offset(cx - u * 6.2f, u * 7.5f), Size(u * 2.2f, u * 9f), CornerRadius(u))
        drawRoundRect(hoodie, Offset(cx + u * 4f, u * 7.5f), Size(u * 2.2f, u * 9f), CornerRadius(u))
        drawRoundRect(hoodie, Offset(cx - u * 4.4f, u * 6.8f), Size(u * 8.8f, u * 10f), CornerRadius(u * 1.5f))
        drawCircle(Color.White, u * 1.3f, Offset(cx, u * 10.5f)) // logo
        val pants = Path().apply {
            moveTo(cx - u * 4f, u * 16.5f); lineTo(cx + u * 4f, u * 16.5f)
            lineTo(cx + u * 4.6f, u * 26.5f); lineTo(cx + u * 0.4f, u * 26.5f)
            lineTo(cx, u * 19f); lineTo(cx - u * 0.4f, u * 26.5f)
            lineTo(cx - u * 4.6f, u * 26.5f); close()
        }
        drawPath(pants, jeans)
    }
    // Shoes.
    drawRoundRect(shoe, Offset(cx - u * 3.6f, u * 26.5f), Size(u * 3.2f, u * 1.4f), CornerRadius(u * 0.6f))
    drawRoundRect(shoe, Offset(cx + u * 0.4f, u * 26.5f), Size(u * 3.2f, u * 1.4f), CornerRadius(u * 0.6f))
    // Photo frame.
    drawRoundRect(Color(0x22000000), Offset(u * 0.5f, u * 0.3f), Size(size.width - u, size.height - u * 0.6f), CornerRadius(u), style = Stroke(u * 0.15f))
}