package com.mariomanhique.drip.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Draggable 3D human mannequin wearing the given cut-out garments, keyed by slot (outer, top, bottom, shoes). */
@Composable
expect fun Avatar3D(worn: Map<String, String?>, showBody: Boolean, modifier: Modifier = Modifier)
