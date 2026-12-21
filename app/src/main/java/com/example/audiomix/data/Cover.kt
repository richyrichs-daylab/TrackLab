package com.example.audiomix.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.io.File

/** Vorschaubild (Cover) eines Projekts: liegt als quadratisches JPEG im Audio-Ordner des Projekts. */
object Cover {
    private const val MAX = 512

    fun file(context: Context, projectId: String): File = File(AudioFiles.dir(context, projectId), "cover.jpg")

    fun bytes(context: Context, projectId: String): ByteArray? {
        val f = file(context, projectId)
        return if (f.exists()) runCatching { f.readBytes() }.getOrNull() else null
    }

    fun load(context: Context, projectId: String): ImageBitmap? {
        val f = file(context, projectId)
        if (!f.exists()) return null
        return runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull()
    }

    fun delete(context: Context, projectId: String) {
        file(context, projectId).delete()
    }

    /** Liest ein Bild ein, schneidet es mittig quadratisch zu und speichert es als JPEG. */
    fun save(context: Context, projectId: String, uri: Uri): Boolean {
        return try {
            val cr = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
            var sample = 1
            while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return false
            val orientation = cr.openInputStream(uri)?.use {
                runCatching {
                    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
            val m = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            }
            val upright = if (m.isIdentity) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
            val side = minOf(upright.width, upright.height)
            val square = Bitmap.createBitmap(
                upright, (upright.width - side) / 2, (upright.height - side) / 2, side, side
            )
            val out = minOf(side, MAX)
            val scaled = if (out == side) square else Bitmap.createScaledBitmap(square, out, out, true)
            // Transparente Bilder auf Weiß setzen (JPEG kennt keine Transparenz)
            val flat = Bitmap.createBitmap(out, out, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(flat)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(scaled, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            val bos = ByteArrayOutputStream()
            flat.compress(Bitmap.CompressFormat.JPEG, 88, bos)
            val target = file(context, projectId)
            val tmp = File(target.parentFile, "cover.jpg.tmp")
            tmp.writeBytes(bos.toByteArray())
            if (!tmp.renameTo(target)) {
                target.delete()
                tmp.renameTo(target)
            }
            true
        } catch (e: Exception) {
            false
        } catch (e: OutOfMemoryError) {
            false
        }
    }
}
