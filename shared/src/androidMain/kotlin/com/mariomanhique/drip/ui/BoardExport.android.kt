package com.mariomanhique.drip.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import org.koin.mp.KoinPlatform
import java.io.File

actual fun saveBoardImage(image: ImageBitmap): String? = runCatching {
    val ctx = KoinPlatform.getKoin().get<Context>()
    val file = File(ctx.cacheDir, "board_${System.currentTimeMillis()}.png")
    file.outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    "file://" + file.absolutePath
}.getOrNull()
