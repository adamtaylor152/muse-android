package com.muse360.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Muse360Colors {
    val BgBase = Color(0xFF050509)
    val Surface = Color(0xFF0C0C14)
    val Elevated = Color(0xFF13131F)
    val Highlight = Color(0xFF1B1B2B)
    val TileBg = Color(0xFF08080E)
    val Stroke = Color(0x1AFFFFFF)
    val StrokeStrong = Color(0x2EFFFFFF)
    val MoviesCyan = Color(0xFF64D2FF)
    val TvIndigo = Color(0xFF7D7AFF)
    val MusicViolet = Color(0xFFBF5AF2)
    val Success = Color(0xFF34D399)
    val Warning = Color(0xFFFBBF24)
    val Danger = Color(0xFFF87171)
    val PrimaryText = Color(0xFFF5F5F7)
    val SecondaryText = Color(0xFF9C9CA8)
    val SpectrumBrush = Brush.linearGradient(listOf(MoviesCyan, TvIndigo, MusicViolet))
    val CardGradient = Brush.verticalGradient(listOf(Color(0xFF11111C), Color(0xFF0B0B13)))
    val SpecularRim = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.03f)),
    )
}

@Composable
fun MuseLogoMark(size: Dp = 44.dp, showTile: Boolean = true, modifier: Modifier = Modifier) {
    val tileShape = RoundedCornerShape(size * 0.24f)
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (showTile) {
                    Modifier
                        .clip(tileShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF12121E), Muse360Colors.TileBg),
                            ),
                        )
                        .border(1.dp, Muse360Colors.SpecularRim, tileShape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (showTile) size * 0.08f else 0.dp),
        ) {
            val side = minOf(this.size.width, this.size.height)
            val scale = side / 96f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f

            // Inner lens ring
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = 22f * scale,
                center = Offset(cx, cy),
                style = Stroke(width = 2.4f * scale),
            )

            // Three Tri-Media Lens arcs (Movies Cyan, TV Indigo, Music Violet)
            val arcR = 33f * scale
            val topLeft = Offset(cx - arcR, cy - arcR)
            val arcSize = Size(arcR * 2f, arcR * 2f)
            val arcStroke = Stroke(width = 6.4f * scale, cap = StrokeCap.Round)

            drawArc(Muse360Colors.MoviesCyan, startAngle = -136f, sweepAngle = 92f, useCenter = false, topLeft = topLeft, size = arcSize, style = arcStroke)
            drawArc(Muse360Colors.TvIndigo, startAngle = -16f, sweepAngle = 92f, useCenter = false, topLeft = topLeft, size = arcSize, style = arcStroke)
            drawArc(Muse360Colors.MusicViolet, startAngle = 104f, sweepAngle = 92f, useCenter = false, topLeft = topLeft, size = arcSize, style = arcStroke)

            // Rounded Play core
            val ox = cx - 48f * scale
            val oy = cy - 48f * scale
            val tri = Path().apply {
                moveTo(ox + 41.5f * scale, oy + 36.8f * scale)
                cubicTo(
                    ox + 41.5f * scale, oy + 34.8f * scale,
                    ox + 43.7f * scale, oy + 33.6f * scale,
                    ox + 45.4f * scale, oy + 34.7f * scale,
                )
                lineTo(ox + 62.6f * scale, oy + 45.9f * scale)
                cubicTo(
                    ox + 64.1f * scale, oy + 46.9f * scale,
                    ox + 64.1f * scale, oy + 49.1f * scale,
                    ox + 62.6f * scale, oy + 50.1f * scale,
                )
                lineTo(ox + 45.4f * scale, oy + 61.3f * scale)
                cubicTo(
                    ox + 43.7f * scale, oy + 62.4f * scale,
                    ox + 41.5f * scale, oy + 61.2f * scale,
                    ox + 41.5f * scale, oy + 59.2f * scale,
                )
                close()
            }
            drawPath(tri, color = Muse360Colors.PrimaryText)
        }
    }
}

@Composable
fun Muse360Lockup(markSize: Dp = 28.dp, fontSize: TextUnit = 21.sp, showMark: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        if (showMark) {
            MuseLogoMark(size = markSize, showTile = true)
        }
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = Muse360Colors.PrimaryText, fontWeight = FontWeight.Bold)) {
                    append("muse ")
                }
                withStyle(SpanStyle(brush = Muse360Colors.SpectrumBrush, fontWeight = FontWeight.ExtraBold)) {
                    append("360")
                }
            },
            fontSize = fontSize,
            letterSpacing = (-0.4).sp,
        )
    }
}
