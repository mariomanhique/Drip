package com.mariomanhique.drip.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val IosGreen = Color(0xFF34C759)

/** Material switch on Android; green-track iOS toggle on iOS. */
@Composable
fun DripSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    if (!isIos) {
        Switch(checked, onCheckedChange, modifier)
        return
    }
    Switch(
        checked, onCheckedChange, modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White, checkedTrackColor = IosGreen, checkedBorderColor = IosGreen,
            uncheckedThumbColor = Color.White, uncheckedTrackColor = Color(0xFF8E8E93).copy(alpha = 0.3f), uncheckedBorderColor = Color.Transparent,
        ),
    )
}

/** Rounded, flat popup menu on iOS. */
@Composable
fun DripDropdownMenu(expanded: Boolean, onDismissRequest: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    if (!isIos) {
        DropdownMenu(expanded, onDismissRequest, modifier, content = content)
        return
    }
    DropdownMenu(
        expanded, onDismissRequest, modifier,
        shape = RoundedCornerShape(14.dp), containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp, shadowElevation = 12.dp, content = content,
    )
}

/** Bottom sheet with iOS-style 12dp top corners and no tonal tint. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DripSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!isIos) {
        ModalBottomSheet(onDismissRequest, sheetState = sheetState, content = content)
        return
    }
    ModalBottomSheet(
        onDismissRequest, sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp, content = content,
    )
}
