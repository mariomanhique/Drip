package com.mariomanhique.drip.ui

import androidx.compose.ui.graphics.ImageBitmap

/** Encodes the bitmap to a PNG in temporary storage and returns its file URI, or null on failure. */
expect fun saveBoardImage(image: ImageBitmap): String?
