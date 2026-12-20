package com.mariomanhique.drip.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mariomanhique.drip.data.local.LOCKER_EXTENSION_MIN
import com.mariomanhique.drip.data.local.LOCKER_MAX_EXTENSIONS
import com.mariomanhique.drip.data.local.LockerUsage
import com.mariomanhique.drip.data.local.SettingsStore
import com.mariomanhique.drip.resources.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

private fun today() = (Clock.System.now().toEpochMilliseconds() / 86_400_000L).toString()

/** Counts foreground time while composed and blocks the app once the daily limit is used up. */
@Composable
fun DripLocker(settings: SettingsStore) {
    val limit by settings.lockerLimitMin.collectAsState(0)
    val usage by settings.lockerUsage.collectAsState(LockerUsage())
    val scope = rememberCoroutineScope()
    val day = today()
    val current = if (usage.day == day) usage else LockerUsage(day)
    val allowedMs = (limit + current.extensions * LOCKER_EXTENSION_MIN) * 60_000L
    val locked = limit > 0 && current.usedMs >= allowedMs
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)

    LaunchedEffect(limit > 0, locked, resumed) {
        if (limit <= 0 || locked || !resumed) return@LaunchedEffect
        while (true) {
            delay(5_000)
            settings.addLockerUsage(today(), 5_000)
        }
    }
    if (!locked) return

    Box(
        Modifier.fillMaxSize().background(Color(0xFF0B0B10)).clickable(enabled = true, indication = null, interactionSource = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("⏳", fontSize = 56.sp)
            Text(stringResource(Res.string.locker_title), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                stringResource(Res.string.locker_body, current.usedMs / 60_000),
                color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            val canExtend = current.extensions < LOCKER_MAX_EXTENSIONS
            if (canExtend) {
                LockerButton(stringResource(Res.string.locker_add, LOCKER_EXTENSION_MIN), DripCoral, Color.Black) {
                    scope.launch { settings.addLockerExtension(today()) }
                }
                Text(
                    stringResource(Res.string.locker_left, LOCKER_MAX_EXTENSIONS - current.extensions),
                    color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp,
                )
            } else {
                Text(stringResource(Res.string.locker_no_more), color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, textAlign = TextAlign.Center)
            }
            LockerButton(stringResource(Res.string.locker_close), Color.White.copy(alpha = 0.12f), Color.White) { closeApp() }
        }
    }
}

@Composable
private fun LockerButton(text: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick).padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
}
