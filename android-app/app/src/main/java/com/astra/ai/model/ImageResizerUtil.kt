package com.astra.ai.model

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File

object ImageResizerUtil {
    fun compressToTargetKb(
        context: Context,
        sourceUri: Uri,
        targetMaxKb: Int = 45,
        outputName: String = "astra_resized.jpg"
    ): File? {
        // Bade (48MP+) photos par OOM se bachne ke liye pehle bounds padh kar downsample karein
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 2048 || bounds.outHeight / (sample * 2) >= 2048) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val original = context.contentResolver.openInputStream(sourceUri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        var scaled = original
        var quality = 92
        val baos = ByteArrayOutputStream()

        while (true) {
            baos.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            val kb = baos.size() / 1024
            if (kb <= targetMaxKb || (quality <= 20 && scaled.width <= 320)) break
            if (quality > 25) {
                quality -= 8
            } else {
                scaled = Bitmap.createScaledBitmap(
                    scaled,
                    (scaled.width * 0.8f).toInt().coerceAtLeast(300),
                    (scaled.height * 0.8f).toInt().coerceAtLeast(300),
                    true
                )
                quality = 75
            }
        }

        val outFile = File(context.cacheDir, outputName)
        outFile.writeBytes(baos.toByteArray())
        return outFile
    }
}
