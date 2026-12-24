package com.vijaylaxmi.shop

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import java.io.File

private const val INK = 0xFF221B16.toInt()
private const val GREY = 0xFF6E655E.toInt()
private const val QUIET = 3

/** The code as round dots with rounded corner "eyes", as the website draws it. */
fun qrBitmap(text: String, size: Int): Bitmap {
    val modules = Encoder.encode(text, ErrorCorrectionLevel.M).matrix
    val count = modules.width
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    val unit = size.toFloat() / (count + 2 * QUIET)
    canvas.scale(unit, unit)
    canvas.translate(QUIET.toFloat(), QUIET.toFloat())
    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK }
    val corners = listOf(0 to 0, count - 7 to 0, 0 to count - 7)
    for (y in 0 until count) for (x in 0 until count) {
        val eye = corners.any { (cx, cy) -> x in cx until cx + 7 && y in cy until cy + 7 }
        if (!eye && modules.get(x, y).toInt() == 1) canvas.drawCircle(x + 0.5f, y + 0.5f, 0.47f, ink)
    }
    val ring = Paint(ink).apply { style = Paint.Style.STROKE; strokeWidth = 1f }
    for ((x, y) in corners) {
        canvas.drawRoundRect(x + 0.5f, y + 0.5f, x + 6.5f, y + 6.5f, 2f, 2f, ring)
        canvas.drawRoundRect(x + 2f, y + 2f, x + 5f, y + 5f, 1f, 1f, ink)
    }
    return bitmap
}

data class ReceiptText(
    val subtitle: String,
    val code: String?,
    val heading: String,
    val facts: List<Pair<String, String>>,
    val items: List<Pair<String, String>>,
    val total: Pair<String, String>,
)

/** The whole receipt on white, to keep or send. */
fun receiptBitmap(receipt: ReceiptText): Bitmap {
    val width = 1080
    val margin = 64f
    val inner = width - 2 * margin

    fun paint(size: Float, color: Int = INK, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    // Each piece knows its height, and is drawn once the picture's height is known.
    val pieces = mutableListOf<Pair<Float, (Canvas, Float) -> Unit>>()
    fun space(height: Float) = pieces.add(height to { _, _ -> })
    fun block(text: String, paint: TextPaint, x: Float, w: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, w.toInt()).setAlignment(align).build()
    fun line(text: String, paint: TextPaint, align: Layout.Alignment = Layout.Alignment.ALIGN_CENTER) {
        val layout = block(text, paint, margin, inner, align)
        pieces.add(layout.height.toFloat() to { c, y -> c.save(); c.translate(margin, y); layout.draw(c); c.restore() })
    }
    fun pair(left: String, right: String, paint: TextPaint) {
        val rightWidth = paint.measureText(right) + 1
        val a = block(left, paint, margin, inner - rightWidth - 24)
        val b = block(right, paint, margin, rightWidth)
        pieces.add(maxOf(a.height, b.height).toFloat() to { c, y ->
            c.save(); c.translate(margin, y); a.draw(c); c.restore()
            c.save(); c.translate(width - margin - rightWidth, y); b.draw(c); c.restore()
        })
    }
    fun rule() = pieces.add(48f to { c, y -> c.drawRect(margin, y + 23, width - margin, y + 25, paint(1f, 0xFFE7E3DD.toInt())) })

    space(margin)
    line("Vijay Laxmi Oil & Flour Mill", paint(46f, bold = true))
    line(receipt.subtitle, paint(32f, GREY))
    space(32f)
    receipt.code?.let {
        val qr = qrBitmap(it, 560)
        pieces.add(560f to { c, y -> c.drawBitmap(qr, (width - 560) / 2f, y, null) })
    }
    line(receipt.heading, paint(52f, bold = true))
    rule()
    for ((label, value) in receipt.facts) {
        line(label, paint(28f, GREY), Layout.Alignment.ALIGN_NORMAL)
        line(value, paint(34f), Layout.Alignment.ALIGN_NORMAL)
        space(14f)
    }
    rule()
    for ((name, amount) in receipt.items) pair(name, amount, paint(34f))
    space(12f)
    pair(receipt.total.first, receipt.total.second, paint(40f, bold = true))
    space(margin)

    val bitmap = Bitmap.createBitmap(width, pieces.sumOf { it.first.toDouble() }.toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    var y = 0f
    for ((height, draw) in pieces) {
        draw(canvas, y)
        y += height
    }
    return bitmap
}

/** Puts the picture among the phone's photos. */
fun saveToPhotos(context: Context, bitmap: Bitmap, name: String) {
    if (Build.VERSION.SDK_INT >= 29) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
        }
        val resolver = context.contentResolver
        val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        checkNotNull(resolver.openOutputStream(uri)).use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    } else {
        @Suppress("DEPRECATION")
        val folder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES).apply { mkdirs() }
        val file = File(folder, name)
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        MediaScannerConnection.scanFile(context, arrayOf(file.path), arrayOf("image/png"), null)
    }
}
