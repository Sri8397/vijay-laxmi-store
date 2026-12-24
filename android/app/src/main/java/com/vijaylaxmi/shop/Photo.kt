package com.vijaylaxmi.shop

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import java.io.ByteArrayOutputStream

private const val LONGEST = 1000

/** A photo from the gallery or camera, the right way up and small enough to keep with the shop. */
fun shrink(context: Context, uri: Uri): Bitmap? = runCatching {
    val picture = if (Build.VERSION.SDK_INT >= 28) {
        // ImageDecoder turns the picture the way it was held.
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            val scale = minOf(1f, LONGEST.toFloat() / maxOf(info.size.width, info.size.height))
            decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        older(context, uri)
    }
    // A see-through picture would otherwise turn black as a JPEG.
    Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888).also {
        Canvas(it).apply { drawColor(Color.WHITE); drawBitmap(picture, 0f, 0f, null) }
    }
}.getOrNull()

private fun older(context: Context, uri: Uri): Bitmap {
    fun open() = checkNotNull(context.contentResolver.openInputStream(uri))
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, size) }
    var sample = 1
    while (maxOf(size.outWidth, size.outHeight) / (sample * 2) >= LONGEST) sample *= 2
    val rough = checkNotNull(open().use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) })
    val turn = when (open().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    val scale = minOf(1f, LONGEST.toFloat() / maxOf(rough.width, rough.height))
    val matrix = Matrix().apply { postScale(scale, scale); postRotate(turn) }
    return Bitmap.createBitmap(rough, 0, 0, rough.width, rough.height, matrix, true)
}

/** The form the server takes a photo in.  Drawing it afresh left behind where it was taken. */
fun dataUrl(picture: Bitmap): String {
    val out = ByteArrayOutputStream()
    picture.compress(Bitmap.CompressFormat.JPEG, 82, out)
    return "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}
