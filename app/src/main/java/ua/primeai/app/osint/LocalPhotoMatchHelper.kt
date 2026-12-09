package ua.primeai.app.osint

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.InputStream

data class LocalPhotoMatch(val uri: Uri, val similarityPercent: Int, val hammingDistance: Int)

/**
 * Perceptual-hash comparison against images the user explicitly selected into
 * their own on-device library. Images are decoded and compared locally only.
 */
class LocalPhotoMatchHelper {
    fun search(context: Context, query: Uri, candidates: List<Uri>, maxResults: Int = 15): List<LocalPhotoMatch> {
        val queryHash = hash(context, query) ?: return emptyList()
        return candidates.asSequence()
            .filter { it != query }
            .mapNotNull { uri ->
                val candidateHash = hash(context, uri) ?: return@mapNotNull null
                val distance = java.lang.Long.bitCount(queryHash xor candidateHash)
                LocalPhotoMatch(uri, ((64 - distance) * 100 / 64), distance)
            }
            .filter { it.hammingDistance <= 20 }
            .sortedBy { it.hammingDistance }
            .take(maxResults.coerceIn(1, 50))
            .toList()
    }

    private fun hash(context: Context, uri: Uri): Long? {
        val bitmap = decodeSmall(context, uri) ?: return null
        val gray = Array(32) { y -> IntArray(32) { x ->
            val pixel = bitmap.getPixel(x, y)
            val r = (pixel shr 16) and 255
            val g = (pixel shr 8) and 255
            val b = pixel and 255
            (0.299 * r + 0.587 * g + 0.114 * b).toInt()
        } }
        bitmap.recycle()
        val coefficients = ArrayList<Double>(63)
        for (v in 0 until 8) for (u in 0 until 8) {
            if (u == 0 && v == 0) continue
            var sum = 0.0
            for (y in 0 until 32) for (x in 0 until 32) {
                sum += gray[y][x] *
                    kotlin.math.cos((2 * x + 1) * u * Math.PI / 64.0) *
                    kotlin.math.cos((2 * y + 1) * v * Math.PI / 64.0)
            }
            coefficients += sum
        }
        val median = coefficients.sorted()[coefficients.size / 2]
        var bits = 0L
        var index = 0
        for (v in 0 until 8) for (u in 0 until 8) {
            if (u == 0 && v == 0) continue
            var sum = 0.0
            for (y in 0 until 32) for (x in 0 until 32) {
                sum += gray[y][x] *
                    kotlin.math.cos((2 * x + 1) * u * Math.PI / 64.0) *
                    kotlin.math.cos((2 * y + 1) * v * Math.PI / 64.0)
            }
            if (sum >= median) bits = bits or (1L shl index)
            index++
        }
        return bits
    }

    private fun decodeSmall(context: Context, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) sample *= 2
        val decoded = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                })
            }
        }.getOrNull() ?: return null
        val scaled = Bitmap.createScaledBitmap(decoded, 32, 32, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }
}
