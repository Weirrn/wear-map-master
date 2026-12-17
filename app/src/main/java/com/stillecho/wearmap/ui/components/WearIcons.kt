package com.stillecho.wearmap.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Crisp rounded-stroke vector icons designed specifically for high-DPI Wear OS round screens. */
enum class WearIconType {
    Map,
    Search,
    Mic,
    Pin,
    Locate,
    Compass,
    Close,
    ChevronRight,
    Check,
    Play,
    Pause,
    Stop,
    Route,
    Stats,
    Volume,
    Vibrate,
    Walk,
    Run,
    Bike,
    Hike,
    Transit,
    History,
    Settings,
    Food,
    Shop,
    Coffee,
    Subway,
    Flag,
    Plus,
    FitBounds,
    More,
    ListView,
    Trash,
    Sparkle,
    Aod,
    RecordDot,
}

@Composable
fun WearGlyph(
    icon: WearIconType,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val strokeWidth = (this.size.minDimension * 0.115f).coerceAtLeast(1.8.dp.toPx())
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height

        when (icon) {
            WearIconType.Map -> drawMapIcon(tint, stroke, w, h)
            WearIconType.Search -> {
                drawCircle(
                    color = tint,
                    radius = w * 0.29f,
                    center = Offset(w * 0.43f, h * 0.43f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.65f, h * 0.65f),
                    end = Offset(w * 0.88f, h * 0.88f),
                    strokeWidth = strokeWidth * 1.1f,
                    cap = StrokeCap.Round,
                )
            }
            WearIconType.Mic -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.35f, h * 0.12f),
                    size = Size(w * 0.30f, h * 0.46f),
                    cornerRadius = CornerRadius(w * 0.15f),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.22f, h * 0.28f),
                    size = Size(w * 0.56f, h * 0.44f),
                    style = stroke,
                )
                drawLine(tint, Offset(w * 0.50f, h * 0.72f), Offset(w * 0.50f, h * 0.88f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.34f, h * 0.88f), Offset(w * 0.66f, h * 0.88f), strokeWidth, StrokeCap.Round)
            }
            WearIconType.Pin -> {
                val path = Path().apply {
                    moveTo(w * 0.50f, h * 0.88f)
                    cubicTo(w * 0.22f, h * 0.58f, w * 0.20f, h * 0.36f, w * 0.26f, h * 0.24f)
                    cubicTo(w * 0.35f, h * 0.08f, w * 0.65f, h * 0.08f, w * 0.74f, h * 0.24f)
                    cubicTo(w * 0.80f, h * 0.36f, w * 0.78f, h * 0.58f, w * 0.50f, h * 0.88f)
                    close()
                }
                drawPath(path, tint, style = stroke)
                drawCircle(tint, radius = w * 0.10f, center = Offset(w * 0.50f, h * 0.38f))
            }
            WearIconType.Locate -> {
                drawCircle(tint, radius = w * 0.29f, style = stroke)
                drawCircle(tint, radius = w * 0.11f)
                drawLine(tint, Offset(center.x, h * 0.04f), Offset(center.x, h * 0.18f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(center.x, h * 0.82f), Offset(center.x, h * 0.96f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.04f, center.y), Offset(w * 0.18f, center.y), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.82f, center.y), Offset(w * 0.96f, center.y), strokeWidth, StrokeCap.Round)
            }
            WearIconType.Compass -> {
                val arrow = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.76f, h * 0.84f)
                    lineTo(w * 0.50f, h * 0.68f)
                    lineTo(w * 0.24f, h * 0.84f)
                    close()
                }
                drawPath(arrow, tint)
            }
            WearIconType.Close -> {
                val inset = w * 0.22f
                drawLine(tint, Offset(inset, inset), Offset(w - inset, h - inset), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w - inset, inset), Offset(inset, h - inset), strokeWidth, StrokeCap.Round)
            }
            WearIconType.ChevronRight -> {
                val path = Path().apply {
                    moveTo(w * 0.36f, h * 0.22f)
                    lineTo(w * 0.66f, h * 0.50f)
                    lineTo(w * 0.36f, h * 0.78f)
                }
                drawPath(path, tint, style = stroke)
            }
            WearIconType.Check -> {
                val path = Path().apply {
                    moveTo(w * 0.18f, h * 0.52f)
                    lineTo(w * 0.42f, h * 0.76f)
                    lineTo(w * 0.84f, h * 0.26f)
                }
                drawPath(path, tint, style = Stroke(strokeWidth * 1.25f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            WearIconType.Play -> {
                val path = Path().apply {
                    moveTo(w * 0.30f, h * 0.20f)
                    lineTo(w * 0.80f, h * 0.50f)
                    lineTo(w * 0.30f, h * 0.80f)
                    close()
                }
                drawPath(path, tint)
            }
            WearIconType.Pause -> {
                drawLine(tint, Offset(w * 0.35f, h * 0.22f), Offset(w * 0.35f, h * 0.78f), strokeWidth * 1.35f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.65f, h * 0.22f), Offset(w * 0.65f, h * 0.78f), strokeWidth * 1.35f, StrokeCap.Round)
            }
            WearIconType.Stop -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.24f, h * 0.24f),
                    size = Size(w * 0.52f, h * 0.52f),
                    cornerRadius = CornerRadius(w * 0.12f),
                )
            }
            WearIconType.Route -> {
                drawCircle(tint, radius = w * 0.10f, center = Offset(w * 0.24f, h * 0.76f))
                drawCircle(tint, radius = w * 0.11f, center = Offset(w * 0.76f, h * 0.24f), style = stroke)
                val path = Path().apply {
                    moveTo(w * 0.24f, h * 0.64f)
                    cubicTo(w * 0.24f, h * 0.32f, w * 0.76f, h * 0.68f, w * 0.76f, h * 0.36f)
                }
                drawPath(path, tint, style = stroke)
            }
            WearIconType.Stats -> {
                drawLine(tint, Offset(w * 0.22f, h * 0.80f), Offset(w * 0.22f, h * 0.52f), strokeWidth * 1.3f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.80f), Offset(w * 0.50f, h * 0.22f), strokeWidth * 1.3f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.78f, h * 0.80f), Offset(w * 0.78f, h * 0.40f), strokeWidth * 1.3f, StrokeCap.Round)
            }
            WearIconType.Volume -> {
                val speaker = Path().apply {
                    moveTo(w * 0.16f, h * 0.40f)
                    lineTo(w * 0.34f, h * 0.40f)
                    lineTo(w * 0.56f, h * 0.22f)
                    lineTo(w * 0.56f, h * 0.78f)
                    lineTo(w * 0.34f, h * 0.60f)
                    lineTo(w * 0.16f, h * 0.60f)
                    close()
                }
                drawPath(speaker, tint, style = stroke)
                drawArc(tint, -40f, 80f, false, Offset(w * 0.54f, h * 0.28f), Size(w * 0.30f, h * 0.44f), style = stroke)
            }
            WearIconType.Vibrate -> {
                drawRoundRect(tint, Offset(w * 0.34f, h * 0.20f), Size(w * 0.32f, h * 0.60f), CornerRadius(w * 0.08f), style = stroke)
                drawLine(tint, Offset(w * 0.16f, h * 0.34f), Offset(w * 0.16f, h * 0.66f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.84f, h * 0.34f), Offset(w * 0.84f, h * 0.66f), strokeWidth, StrokeCap.Round)
            }
            WearIconType.Walk -> {
                drawCircle(tint, w * 0.095f, Offset(w * 0.54f, h * 0.18f))
                drawLine(tint, Offset(w * 0.52f, h * 0.30f), Offset(w * 0.46f, h * 0.58f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.38f), Offset(w * 0.70f, h * 0.52f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.38f), Offset(w * 0.32f, h * 0.50f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.46f, h * 0.58f), Offset(w * 0.66f, h * 0.86f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.46f, h * 0.58f), Offset(w * 0.32f, h * 0.86f), strokeWidth, StrokeCap.Round)
            }
            WearIconType.Run -> {
                drawCircle(tint, w * 0.095f, Offset(w * 0.64f, h * 0.18f))
                drawLine(tint, Offset(w * 0.56f, h * 0.32f), Offset(w * 0.44f, h * 0.56f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.54f, h * 0.38f), Offset(w * 0.76f, h * 0.44f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.54f, h * 0.38f), Offset(w * 0.30f, h * 0.46f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.44f, h * 0.56f), Offset(w * 0.68f, h * 0.74f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.44f, h * 0.56f), Offset(w * 0.24f, h * 0.82f), strokeWidth, StrokeCap.Round)
            }
            WearIconType.Bike -> {
                drawCircle(tint, w * 0.17f, Offset(w * 0.25f, h * 0.68f), style = stroke)
                drawCircle(tint, w * 0.17f, Offset(w * 0.75f, h * 0.68f), style = stroke)
                val frame = Path().apply {
                    moveTo(w * 0.25f, h * 0.68f)
                    lineTo(w * 0.48f, h * 0.38f)
                    lineTo(w * 0.68f, h * 0.38f)
                    lineTo(w * 0.75f, h * 0.68f)
                }
                drawPath(frame, tint, style = stroke)
                drawLine(tint, Offset(w * 0.48f, h * 0.38f), Offset(w * 0.52f, h * 0.68f), strokeWidth, StrokeCap.Round)
            }
            WearIconType.Hike -> {
                val mountain = Path().apply {
                    moveTo(w * 0.12f, h * 0.80f)
                    lineTo(w * 0.42f, h * 0.24f)
                    lineTo(w * 0.60f, h * 0.56f)
                    lineTo(w * 0.72f, h * 0.38f)
                    lineTo(w * 0.90f, h * 0.80f)
                    close()
                }
                drawPath(mountain, tint, style = stroke)
            }
            WearIconType.Transit, WearIconType.Subway -> {
                drawRoundRect(tint, Offset(w * 0.22f, h * 0.14f), Size(w * 0.56f, h * 0.62f), CornerRadius(w * 0.14f), style = stroke)
                drawLine(tint, Offset(w * 0.22f, h * 0.48f), Offset(w * 0.78f, h * 0.48f), strokeWidth, StrokeCap.Round)
                drawCircle(tint, w * 0.055f, Offset(w * 0.36f, h * 0.62f))
                drawCircle(tint, w * 0.055f, Offset(w * 0.64f, h * 0.62f))
                drawLine(tint, Offset(w * 0.34f, h * 0.78f), Offset(w * 0.26f, h * 0.90f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.66f, h * 0.78f), Offset(w * 0.74f, h * 0.90f), strokeWidth, StrokeCap.Round)
            }
            WearIconType.History -> {
                drawArc(tint, -45f, 290f, false, Offset(w * 0.16f, h * 0.16f), Size(w * 0.68f, h * 0.68f), style = stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.32f), Offset(w * 0.50f, h * 0.52f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.52f), Offset(w * 0.66f, h * 0.60f), strokeWidth, StrokeCap.Round)
            }
            WearIconType.Settings -> {
                drawCircle(tint, w * 0.18f, style = stroke)
                for (angle in 0 until 360 step 60) {
                    val rad = Math.toRadians(angle.toDouble())
                    val r1 = w * 0.29f
                    val r2 = w * 0.41f
                    drawLine(
                        tint,
                        Offset(center.x + (r1 * kotlin.math.cos(rad)).toFloat(), center.y + (r1 * kotlin.math.sin(rad)).toFloat()),
                        Offset(center.x + (r2 * kotlin.math.cos(rad)).toFloat(), center.y + (r2 * kotlin.math.sin(rad)).toFloat()),
                        strokeWidth * 1.15f,
                        StrokeCap.Round,
                    )
                }
            }
            WearIconType.Food -> {
                drawLine(tint, Offset(w * 0.30f, h * 0.16f), Offset(w * 0.30f, h * 0.84f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.20f, h * 0.16f), Offset(w * 0.20f, h * 0.42f), strokeWidth * 0.85f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.40f, h * 0.16f), Offset(w * 0.40f, h * 0.42f), strokeWidth * 0.85f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.20f, h * 0.42f), Offset(w * 0.40f, h * 0.42f), strokeWidth * 0.85f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.68f, h * 0.18f), Offset(w * 0.68f, h * 0.84f), strokeWidth, StrokeCap.Round)
                drawArc(tint, -90f, 180f, false, Offset(w * 0.54f, h * 0.16f), Size(w * 0.28f, h * 0.36f), style = stroke)
            }
            WearIconType.Shop -> {
                drawRoundRect(tint, Offset(w * 0.20f, h * 0.34f), Size(w * 0.60f, h * 0.50f), CornerRadius(w * 0.10f), style = stroke)
                drawArc(tint, 180f, 180f, false, Offset(w * 0.34f, h * 0.14f), Size(w * 0.32f, h * 0.38f), style = stroke)
            }
            WearIconType.Coffee -> {
                drawRoundRect(tint, Offset(w * 0.18f, h * 0.34f), Size(w * 0.50f, h * 0.46f), CornerRadius(w * 0.10f), style = stroke)
                drawArc(tint, -90f, 180f, false, Offset(w * 0.58f, h * 0.40f), Size(w * 0.24f, h * 0.26f), style = stroke)
                drawLine(tint, Offset(w * 0.32f, h * 0.16f), Offset(w * 0.32f, h * 0.24f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.52f, h * 0.16f), Offset(w * 0.52f, h * 0.24f), strokeWidth, StrokeCap.Round)
            }
            WearIconType.Flag -> {
                drawLine(tint, Offset(w * 0.26f, h * 0.16f), Offset(w * 0.26f, h * 0.86f), strokeWidth, StrokeCap.Round)
                val flag = Path().apply {
                    moveTo(w * 0.26f, h * 0.20f)
                    lineTo(w * 0.78f, h * 0.32f)
                    lineTo(w * 0.26f, h * 0.54f)
                    close()
                }
                drawPath(flag, tint, style = stroke)
            }
            WearIconType.Plus -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.20f), Offset(w * 0.50f, h * 0.80f), strokeWidth * 1.15f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.20f, h * 0.50f), Offset(w * 0.80f, h * 0.50f), strokeWidth * 1.15f, StrokeCap.Round)
            }
            WearIconType.FitBounds -> {
                val c = w * 0.18f
                val l = w * 0.38f
                // Top-left
                drawLine(tint, Offset(c, c), Offset(l, c), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(c, c), Offset(c, l), strokeWidth, StrokeCap.Round)
                // Top-right
                drawLine(tint, Offset(w - c, c), Offset(w - l, c), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w - c, c), Offset(w - c, l), strokeWidth, StrokeCap.Round)
                // Bottom-left
                drawLine(tint, Offset(c, h - c), Offset(l, h - c), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(c, h - c), Offset(c, h - l), strokeWidth, StrokeCap.Round)
                // Bottom-right
                drawLine(tint, Offset(w - c, h - c), Offset(w - l, h - c), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w - c, h - c), Offset(w - c, h - l), strokeWidth, StrokeCap.Round)
            }
            WearIconType.More -> {
                val r = w * 0.08f
                drawCircle(tint, r, Offset(w * 0.24f, center.y))
                drawCircle(tint, r, Offset(w * 0.50f, center.y))
                drawCircle(tint, r, Offset(w * 0.76f, center.y))
            }
            WearIconType.ListView -> {
                drawLine(tint, Offset(w * 0.22f, h * 0.28f), Offset(w * 0.78f, h * 0.28f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.78f, h * 0.50f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.22f, h * 0.72f), Offset(w * 0.62f, h * 0.72f), strokeWidth, StrokeCap.Round)
            }
            WearIconType.Trash -> {
                drawLine(tint, Offset(w * 0.20f, h * 0.28f), Offset(w * 0.80f, h * 0.28f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.40f, h * 0.16f), Offset(w * 0.60f, h * 0.16f), strokeWidth, StrokeCap.Round)
                drawRoundRect(tint, Offset(w * 0.28f, h * 0.28f), Size(w * 0.44f, h * 0.56f), CornerRadius(w * 0.08f), style = stroke)
            }
            WearIconType.Sparkle -> {
                val star = Path().apply {
                    moveTo(w * 0.50f, h * 0.10f)
                    quadraticTo(w * 0.52f, h * 0.48f, w * 0.90f, h * 0.50f)
                    quadraticTo(w * 0.52f, h * 0.52f, w * 0.50f, h * 0.90f)
                    quadraticTo(w * 0.48f, h * 0.52f, w * 0.10f, h * 0.50f)
                    quadraticTo(w * 0.48f, h * 0.48f, w * 0.50f, h * 0.10f)
                    close()
                }
                drawPath(star, tint)
            }
            WearIconType.Aod -> {
                drawCircle(tint, w * 0.34f, style = stroke)
                drawCircle(tint, w * 0.10f)
            }
            WearIconType.RecordDot -> {
                drawCircle(tint.copy(alpha = 0.26f), w * 0.44f)
                drawCircle(tint, w * 0.24f)
            }
        }
    }
}

private fun DrawScope.drawMapIcon(tint: Color, stroke: Stroke, w: Float, h: Float) {
    val p0 = Offset(0.10f * w, 0.24f * h)
    val p1 = Offset(0.37f * w, 0.13f * h)
    val p2 = Offset(0.64f * w, 0.24f * h)
    val p3 = Offset(0.90f * w, 0.13f * h)
    val p4 = Offset(0.90f * w, 0.76f * h)
    val p5 = Offset(0.64f * w, 0.87f * h)
    val p6 = Offset(0.37f * w, 0.76f * h)
    val p7 = Offset(0.10f * w, 0.87f * h)
    val path = Path().apply {
        moveTo(p0.x, p0.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        lineTo(p4.x, p4.y)
        lineTo(p5.x, p5.y)
        lineTo(p6.x, p6.y)
        lineTo(p7.x, p7.y)
        close()
    }
    drawPath(path, tint, style = stroke)
    drawLine(tint, p1, p6, stroke.width, StrokeCap.Round)
    drawLine(tint, p2, p5, stroke.width, StrokeCap.Round)
}
