package com.mmpi1.kepribadian.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val MIN_T = 30
private const val MAX_T = 120
private const val ALERT_T = 70

/** Profil T-skor skala klinis: garis putus-putus merah = T 70 (batas klinis), garis abu = T 50. */
@Composable
fun ProfileChart(points: List<Pair<String, Int>>, modifier: Modifier = Modifier) {
    val textPx = with(LocalDensity.current) { 11.sp.toPx() }
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelArgb = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()

    Canvas(modifier = modifier.fillMaxWidth().height(240.dp)) {
        val left = 40.dp.toPx()
        val right = size.width - 12.dp.toPx()
        val top = 12.dp.toPx()
        val bottom = size.height - 36.dp.toPx()
        val span = (MAX_T - MIN_T).toFloat()

        fun yOf(t: Int): Float {
            val clamped = t.coerceIn(MIN_T, MAX_T)
            return top + (MAX_T - clamped) / span * (bottom - top)
        }

        val stepX = if (points.size > 1) (right - left) / (points.size - 1) else 0f
        val paint = Paint().apply {
            isAntiAlias = true
            textSize = textPx
            color = labelArgb
        }

        // Garis rujukan dan label sumbu Y
        for (t in listOf(30, 50, 70, 90, 110)) {
            val y = yOf(t)
            val isAlert = t == ALERT_T
            drawLine(
                color = if (isAlert) BrandRed else gridColor,
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = if (isAlert) 2.dp.toPx() else 1.dp.toPx(),
                pathEffect = if (isAlert) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null
            )
            paint.textAlign = Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText(t.toString(), left - 6.dp.toPx(), y + textPx / 3f, paint)
        }

        // Garis profil dan titik
        val path = Path()
        paint.textAlign = Paint.Align.CENTER
        points.forEachIndexed { i, (code, t) ->
            val x = left + i * stepX
            val y = yOf(t)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            drawContext.canvas.nativeCanvas.drawText(code, x, size.height - 10.dp.toPx(), paint)
        }
        drawPath(path = path, color = lineColor, style = Stroke(width = 3.dp.toPx()))
        points.forEachIndexed { i, (_, t) ->
            drawCircle(
                color = if (t >= ALERT_T) BrandRed else lineColor,
                radius = 5.dp.toPx(),
                center = Offset(left + i * stepX, yOf(t))
            )
        }
    }
}
