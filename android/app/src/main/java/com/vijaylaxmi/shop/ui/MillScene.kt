package com.vijaylaxmi.shop.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser

// The website's illustration (web/src/components/Scene.svelte), drawn with the same
// 1440 × 330 coordinates: the delivery cart arriving at the mill past mustard fields.

private fun path(d: String) = PathParser().parsePathString(d).toPath()

private class Shapes {
    val mountains = path("M0 230 140 150l130 60 160-96 170 104 140-66 180 90 170-118 160 100 100-50 90 40v116H0Z")
    val cloud = path("M150 84h120a24 24 0 0 0-30-22 34 34 0 0 0-62-4 26 26 0 0 0-28 26Z")
    val cloudSlow = path("M880 62h96a20 20 0 0 0-25-18 28 28 0 0 0-50-2 20 20 0 0 0-21 20Z")
    val houses = listOf(60, 172, 1180, 1290).mapIndexed { i, x ->
        val height = 58 + (i % 2) * 14
        x to path("M$x 262v-${height}l46-34 46 34v${height}Z")
    }
    val walls = path("M470 262V128l150-62 150 62v134Z")
    val roof = path("M456 134 620 62l164 72-7 14-157-68-157 68Z")
    val chimney = path("M712 98V46h26v64Z")
    val door = path("M590 262v-60a30 30 0 0 1 60 0v60Z")
    val spokes = path("M848 172v84M806 214h84M818 184l60 60M878 184l-60 60")
    val sacks = listOf(
        path("M404 262c-8-22 0-40 14-46l-6-12h30l-6 12c14 6 22 24 14 46Z"),
        path("M444 262c-6-18 0-30 11-35l-5-9h24l-5 9c11 5 17 17 11 35Z"),
    )
    val bottles = listOf(786, 908, 932).map { path("M$it 262v-32l5-7v-9h8v9l5 7v32Z") }
    val lane = path("M0 306h1440")
    val beam = path("M186 282 330 252v62Z")
    val drop = path("M56 255s13 15 13 23a13 13 0 0 1-26 0c0-8 13-23 13-23Z")
    val cab = path("M118 258h38l30 26v16h-68Z")
    val glass = path("M128 265h26l16 16h-42Z")
}

private val Ink = Color(0xFF221B16)

/** After dark: moon, lit windows and a headlight. */
private class Paints(val dark: Boolean) {
    private fun pick(day: Long, night: Long) = Color(if (dark) night else day)
    val far = pick(0xFFF1E9DA, 0xFF161616)
    val mid = pick(0xFFDED0B8, 0xFF222222)
    val near = pick(0xFFC2AD8D, 0xFF303030)
    val sun = pick(0xFFF2B705, 0xFFF4F1D8)
    val window = pick(0xFFFFFFFF, 0xFFFFD65C)
    val door = pick(0xFF221B16, 0xFF3A3A3A)
    val stoneEdge = pick(0xFF221B16, 0xFF5A5A5A)
    val sack = pick(0xFFC99A5B, 0xFF6E5532)
    val bottle = pick(0xFFE79A12, 0xFF7F550A)
    val bottleEdge = pick(0xFF221B16, 0xFF130F0C)
    val field = pick(0xFF7D9A4A, 0xFF25301A)
    val flower = pick(0xFFF2B705, 0xFF8F721C)
    val road = pick(0xFF8C7A70, 0xFF1C1C1C)
    val lane = pick(0xFFFBF8F2, 0xFF555555)
}

@Composable
fun MillScene(modifier: Modifier = Modifier) {
    val dark = isDark()
    val shapes = remember { Shapes() }
    val paints = remember(dark) { Paints(dark) }
    val sign = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Mustard.toArgb()
            textSize = 24f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }
    val motion = rememberInfiniteTransition(label = "mill")
    val turn by motion.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "wheel")
    val puff by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "smoke")
    val drift by motion.animateFloat(0f, 70f, infiniteRepeatable(tween(16000, easing = EaseInOut), RepeatMode.Reverse), label = "cloud")
    val driftSlow by motion.animateFloat(0f, 70f, infiniteRepeatable(tween(24000, easing = EaseInOut), RepeatMode.Reverse), label = "cloud slow")
    val cart = remember { Animatable(200f) }
    LaunchedEffect(Unit) { cart.animateTo(840f, tween(2600, easing = CubicBezierEasing(0.16f, 0.7f, 0.2f, 1f))) }

    Canvas(modifier.clipToBounds()) {
        // Fill the space, keeping the road at the bottom and the mill in the middle.
        val zoom = maxOf(size.width / 1440f, size.height / 330f)
        withTransform({
            translate((size.width - 1440f * zoom) / 2, size.height - 330f * zoom)
            scale(zoom, zoom, Offset.Zero)
        }) {
            drawCircle(paints.sun, 52f, Offset(1160f, 80f))
            translate(left = drift) { drawPath(shapes.cloud, paints.far) }
            translate(left = driftSlow) { drawPath(shapes.cloudSlow, paints.far) }
            drawPath(shapes.mountains, paints.far)

            for ((x, house) in shapes.houses) {
                drawPath(house, paints.mid)
                box(x + 18f, 222f, 18f, 18f, 2f, paints.window)
                box(x + 56f, 222f, 18f, 18f, 2f, paints.window)
            }
            listOf(310f, 352f, 980f, 1122f, 1400f).forEachIndexed { i, x ->
                drawRect(paints.near, Offset(x - 3, 220f), Size(6f, 40f))
                drawCircle(if (i % 2 == 1) paints.near else paints.mid, if (i % 2 == 1) 19f else 26f, Offset(x, 212f))
            }

            // the mill
            drawPath(shapes.walls, paints.mid)
            drawPath(shapes.roof, paints.near)
            drawPath(shapes.chimney, paints.mid)
            for (i in 0..2) {
                val age = (puff + 1f - i / 3f) % 1f
                drawCircle(
                    paints.far, 11f * (0.6f + 1.2f * age), Offset(726f + 34f * age, 34f - 30f * age),
                    alpha = 0.95f * (1f - age),
                )
            }
            box(532f, 134f, 176f, 36f, 5f, paints.door)
            drawContext.canvas.nativeCanvas.drawText("विजय लक्ष्मी", 620f, 160f, sign)
            box(494f, 190f, 40f, 40f, 3f, paints.window)
            box(706f, 190f, 40f, 40f, 3f, paints.window)
            drawPath(shapes.door, paints.door)

            // grinding wheel
            rotate(turn, Offset(848f, 214f)) {
                drawCircle(paints.mid, 46f, Offset(848f, 214f))
                drawCircle(paints.stoneEdge, 46f, Offset(848f, 214f), style = Stroke(7f))
                drawPath(shapes.spokes, paints.stoneEdge, style = Stroke(4f))
                drawCircle(Mustard, 9f, Offset(848f, 214f))
            }

            for (sack in shapes.sacks) outlined(sack, paints.sack, paints.bottleEdge, 3f)
            for (bottle in shapes.bottles) outlined(bottle, paints.bottle, paints.bottleEdge, 2.5f)

            // mustard field and road
            drawRect(paints.field, Offset(0f, 258f), Size(1440f, 22f))
            for (i in 0 until 72) {
                drawCircle(paints.flower, if (i % 2 == 1) 4f else 5.5f, Offset(i * 20f + 8, if (i % 3 != 0) 259f else 266f))
            }
            drawRect(paints.road, Offset(0f, 280f), Size(1440f, 50f))
            drawPath(shapes.lane, paints.lane, style = Stroke(3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(26f, 22f))))

            // delivery cart
            translate(left = cart.value) {
                if (paints.dark) drawPath(shapes.beam, Color(0xFFFFE9A3), alpha = 0.45f)
                box(0f, 244f, 112f, 56f, 7f, Color.White)
                drawRoundRect(Ink, Offset(0f, 244f), Size(112f, 56f), CornerRadius(7f), style = Stroke(3f))
                drawPath(shapes.drop, Color(0xFFE0A100))
                outlined(shapes.cab, Color.White, Ink, 3f)
                drawPath(shapes.glass, Color.White)
                drawPath(shapes.glass, Ink, style = Stroke(3f))
                for (x in listOf(30f, 156f)) {
                    drawCircle(Ink, 14f, Offset(x, 300f))
                    drawCircle(Mustard, 4f, Offset(x, 300f))
                }
            }
        }
    }
}

private fun DrawScope.box(x: Float, y: Float, width: Float, height: Float, corner: Float, color: Color) =
    drawRoundRect(color, Offset(x, y), Size(width, height), CornerRadius(corner))

private fun DrawScope.outlined(shape: androidx.compose.ui.graphics.Path, fill: Color, edge: Color, width: Float) {
    drawPath(shape, fill)
    drawPath(shape, edge, style = Stroke(width))
}
