package com.mariomanhique.drip.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** Material alert on Android; centered card with hairline-divided buttons on iOS. */
@Composable
fun DripAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    if (!isIos) {
        AlertDialog(onDismissRequest, confirmButton, modifier, dismissButton, title = title, text = text)
        return
    }
    val divider = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    Dialog(onDismissRequest) {
        Column(
            modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (title != null || text != null) {
                Column(Modifier.padding(horizontal = 16.dp).padding(top = 20.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    title?.let {
                        ProvideTextStyle(LocalTextStyle.current.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)) { it() }
                    }
                    text?.let {
                        Box(Modifier.padding(top = if (title != null) 6.dp else 0.dp)) {
                            ProvideTextStyle(LocalTextStyle.current.copy(fontSize = 13.sp, textAlign = TextAlign.Center)) { it() }
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(divider))
            if (dismissButton != null) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(Modifier.weight(1f).heightIn(min = 48.dp).fillMaxHeight(), contentAlignment = Alignment.Center) { dismissButton() }
                    Box(Modifier.width(0.5.dp).fillMaxHeight().background(divider))
                    Box(Modifier.weight(1f).heightIn(min = 48.dp).fillMaxHeight(), contentAlignment = Alignment.Center) { confirmButton() }
                }
            } else {
                Box(Modifier.fillMaxWidth().padding(vertical = 2.dp), contentAlignment = Alignment.Center) { confirmButton() }
            }
        }
    }
}
