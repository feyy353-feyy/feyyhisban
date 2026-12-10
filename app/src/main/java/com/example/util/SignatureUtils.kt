package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/**
 * Normalized 2D signature stroke serialization (coordinates in 0f..1f)
 * Format: "x1,y1;x2,y2|x3,y3;x4,y4"
 */
object SignatureUtils {

    fun encodeStrokes(strokes: List<List<Pair<Float, Float>>>): String {
        if (strokes.isEmpty()) return ""
        return strokes
            .filter { it.isNotEmpty() }
            .joinToString("|") { stroke ->
                stroke.joinToString(";") { (x, y) ->
                    val rx = (x.coerceIn(0f, 1f) * 1000).roundToInt() / 1000f
                    val ry = (y.coerceIn(0f, 1f) * 1000).roundToInt() / 1000f
                    "$rx,$ry"
                }
            }
            .take(39500)
    }

    fun decodeStrokes(encoded: String): List<List<Pair<Float, Float>>> {
        if (encoded.isBlank()) return emptyList()
        return encoded.split("|").mapNotNull { strokeRaw ->
            val pts = strokeRaw.split(";").mapNotNull { ptRaw ->
                val parts = ptRaw.split(",")
                if (parts.size == 2) {
                    val x = parts[0].toFloatOrNull()
                    val y = parts[1].toFloatOrNull()
                    if (x != null && y != null) x to y else null
                } else null
            }
            if (pts.isNotEmpty()) pts else null
        }
    }

    /**
     * Compresses an image picked via Android Photo Picker into a lightweight Base64 string
     * safe for Firestore storage (Kop Surat <= 200KB, Stempel <= 140KB).
     */
    fun compressUriToBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = 900,
        preserveAlphaPng: Boolean = false
    ): String? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val original = BitmapFactory.decodeStream(input)
            input.close()
            if (original == null) return null

            val scale = minOf(
                maxDimension.toFloat() / original.width.coerceAtLeast(1),
                maxDimension.toFloat() / original.height.coerceAtLeast(1),
                1f
            )
            val targetW = (original.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (original.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(original, targetW, targetH, true)
            } else original

            val out = ByteArrayOutputStream()
            if (preserveAlphaPng) {
                scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
                if (out.size() > 110_000) {
                    out.reset()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
                }
            } else {
                scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
            }
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64Bitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
