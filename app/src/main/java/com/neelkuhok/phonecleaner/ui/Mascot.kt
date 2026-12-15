package com.neelkuhok.phonecleaner.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate

enum class MascotMood { HELLO, SCAN, CLEAN, DONE }

/**
 * Original robot mascot drawn in Compose Canvas.
 * White rounded body, deep-teal face screen, leaf sprout, coral cheeks.
 * Mood changes the prop: wave / magnifier / broom / celebration.
 */
@Composable
fun RobotMascot(modifier: Modifier = Modifier, mood: MascotMood = MascotMood.HELLO) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val u = w / 200f // design unit, canvas is roughly square
        fun x(v: Float) = v * u
        fun y(v: Float) = v * (h / 200f)

        val bodyWhite = Color(0xFFFFFFFF)
        val shade = Color(0xFFDCEFE6)
        val outline = Color(0xFF0E3B3A)
        val face = Color(0xFF0B2E35)
        val leaf = Color(0xFF35C759)
        val leafDark = Color(0xFF1FA84F)
        val teal = Color(0xFF12C2A0)
        val coral = Color(0xFFFF8A75)
        val amber = Color(0xFFFFB84D)
        val eyeGlow = Color(0xFF7CF2C8)

        // ground shadow + soft ring
        drawOval(
            Brush.radialGradient(listOf(teal.copy(alpha = 0.35f), Color.Transparent)),
            topLeft = Offset(x(35f), y(168f)), size = Size(x(130f), y(26f)),
        )

        // confetti for DONE
        if (mood == MascotMood.DONE) {
            val dots = listOf(
                Triple(28f, 42f, coral), Triple(168f, 36f, amber),
                Triple(18f, 92f, teal), Triple(180f, 96f, leaf),
                Triple(44f, 20f, amber), Triple(154f, 16f, coral),
            )
            dots.forEach { (dx, dy, c) ->
                drawCircle(c, radius = x(4f), center = Offset(x(dx), y(dy)))
            }
        }

        // arms (behind body)
        val armStroke = Stroke(width = x(15f), cap = StrokeCap.Round)
        when (mood) {
            MascotMood.HELLO -> {
                drawLine(bodyWhite, Offset(x(52f), y(128f)), Offset(x(30f), y(146f)), x(15f), StrokeCap.Round)
                drawLine(outline.copy(alpha = 0.15f), Offset(x(52f), y(128f)), Offset(x(30f), y(146f)), x(15f), StrokeCap.Round)
                // waving arm up
                drawLine(bodyWhite, Offset(x(148f), y(122f)), Offset(x(172f), y(88f)), x(15f), StrokeCap.Round)
                drawCircle(bodyWhite, x(11f), Offset(x(174f), y(84f)))
                drawCircle(teal, x(5f), Offset(x(174f), y(84f)))
            }
            MascotMood.DONE -> {
                drawLine(bodyWhite, Offset(x(54f), y(124f)), Offset(x(26f), y(92f)), x(15f), StrokeCap.Round)
                drawLine(bodyWhite, Offset(x(146f), y(124f)), Offset(x(174f), y(92f)), x(15f), StrokeCap.Round)
                drawCircle(bodyWhite, x(11f), Offset(x(24f), y(88f)))
                drawCircle(bodyWhite, x(11f), Offset(x(176f), y(88f)))
            }
            else -> {
                drawLine(bodyWhite, Offset(x(52f), y(128f)), Offset(x(34f), y(150f)), x(15f), StrokeCap.Round)
                drawLine(bodyWhite, Offset(x(148f), y(128f)), Offset(x(164f), y(150f)), x(15f), StrokeCap.Round)
            }
        }
        @Suppress("UNUSED_EXPRESSION") armStroke

        // body
        drawRoundRect(
            Brush.verticalGradient(listOf(bodyWhite, shade)),
            topLeft = Offset(x(56f), y(112f)), size = Size(x(88f), y(62f)),
            cornerRadius = CornerRadius(x(30f), y(30f)),
        )
        drawRoundRect(
            outline.copy(alpha = 0.10f),
            topLeft = Offset(x(56f), y(112f)), size = Size(x(88f), y(62f)),
            cornerRadius = CornerRadius(x(30f), y(30f)), style = Stroke(x(2f)),
        )
        // belly leaf badge
        drawCircle(leaf.copy(alpha = 0.16f), x(15f), Offset(x(100f), y(143f)))
        rotate(-35f, Offset(x(100f), y(143f))) {
            drawOval(leaf, topLeft = Offset(x(92f), y(134f)), size = Size(x(16f), y(18f)))
        }
        drawLine(leafDark, Offset(x(94f), y(150f)), Offset(x(106f), y(136f)), x(2.5f), StrokeCap.Round)

        // feet
        drawRoundRect(teal, Offset(x(66f), y(170f)), Size(x(26f), y(10f)),
            CornerRadius(x(5f), y(5f)))
        drawRoundRect(teal, Offset(x(108f), y(170f)), Size(x(26f), y(10f)),
            CornerRadius(x(5f), y(5f)))

        // ear caps
        drawCircle(teal, x(13f), Offset(x(44f), y(82f)))
        drawCircle(teal, x(13f), Offset(x(156f), y(82f)))
        drawCircle(eyeGlow, x(6f), Offset(x(44f), y(82f)))
        drawCircle(eyeGlow, x(6f), Offset(x(156f), y(82f)))

        // head
        drawRoundRect(
            Brush.verticalGradient(listOf(bodyWhite, shade)),
            topLeft = Offset(x(46f), y(38f)), size = Size(x(108f), y(82f)),
            cornerRadius = CornerRadius(x(40f), y(40f)),
        )
        drawRoundRect(
            outline.copy(alpha = 0.10f),
            topLeft = Offset(x(46f), y(38f)), size = Size(x(108f), y(82f)),
            cornerRadius = CornerRadius(x(40f), y(40f)), style = Stroke(x(2f)),
        )
        // face screen
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFF11424B), face)),
            topLeft = Offset(x(58f), y(50f)), size = Size(x(84f), y(58f)),
            cornerRadius = CornerRadius(x(28f), y(28f)),
        )
        // happy closed eyes (arcs)
        val eyeStroke = Stroke(width = x(5f), cap = StrokeCap.Round)
        drawArc(eyeGlow, 200f, 140f, false,
            topLeft = Offset(x(72f), y(70f)), size = Size(x(20f), y(16f)), style = eyeStroke)
        drawArc(eyeGlow, 200f, 140f, false,
            topLeft = Offset(x(108f), y(70f)), size = Size(x(20f), y(16f)), style = eyeStroke)
        // smile
        drawArc(eyeGlow, 20f, 140f, false,
            topLeft = Offset(x(90f), y(82f)), size = Size(x(20f), y(14f)),
            style = Stroke(width = x(4f), cap = StrokeCap.Round))
        // cheeks
        drawCircle(coral.copy(alpha = 0.75f), x(6f), Offset(x(70f), y(92f)))
        drawCircle(coral.copy(alpha = 0.75f), x(6f), Offset(x(130f), y(92f)))

        // leaf sprout
        drawLine(leafDark, Offset(x(100f), y(40f)), Offset(x(100f), y(26f)), x(4f), StrokeCap.Round)
        rotate(-38f, Offset(x(88f), y(24f))) {
            drawOval(Brush.linearGradient(listOf(leaf, leafDark)),
                topLeft = Offset(x(72f), y(14f)), size = Size(x(30f), y(17f)))
        }
        rotate(38f, Offset(x(112f), y(24f))) {
            drawOval(Brush.linearGradient(listOf(Color(0xFF6FE38B), leaf)),
                topLeft = Offset(x(98f), y(12f)), size = Size(x(30f), y(17f)))
        }

        // props
        when (mood) {
            MascotMood.SCAN -> {
                // magnifier in front, lower-left
                drawLine(Color(0xFF8A5A33), Offset(x(58f), y(158f)), Offset(x(76f), y(140f)),
                    x(9f), StrokeCap.Round)
                drawCircle(Color(0xFFBDEBFF).copy(alpha = 0.55f), x(26f), Offset(x(52f), y(128f)))
                drawCircle(teal, x(26f), Offset(x(52f), y(128f)), style = Stroke(x(6f)))
                drawLine(Color.White.copy(alpha = 0.8f), Offset(x(40f), y(116f)),
                    Offset(x(52f), y(108f)), x(4f), StrokeCap.Round)
            }
            MascotMood.CLEAN -> {
                // broom lower-right
                drawLine(Color(0xFF8A5A33), Offset(x(150f), y(112f)), Offset(x(168f), y(152f)),
                    x(7f), StrokeCap.Round)
                val bristles = Path().apply {
                    moveTo(x(160f), y(148f)); lineTo(x(178f), y(148f))
                    lineTo(x(186f), y(178f)); lineTo(x(150f), y(178f)); close()
                }
                drawPath(bristles, Brush.verticalGradient(listOf(amber, Color(0xFFF08C2E))))
                drawLine(Color(0xFFF08C2E), Offset(x(160f), y(160f)), Offset(x(156f), y(176f)), x(3f), StrokeCap.Round)
                drawLine(Color(0xFFF08C2E), Offset(x(170f), y(160f)), Offset(x(170f), y(176f)), x(3f), StrokeCap.Round)
            }
            else -> Unit
        }

        // sparkles
        listOf(24f to 60f, 178f to 130f).forEach { (sx, sy) ->
            drawLine(amber, Offset(x(sx), y(sy - 7f)), Offset(x(sx), y(sy + 7f)), x(3f), StrokeCap.Round)
            drawLine(amber, Offset(x(sx - 7f), y(sy)), Offset(x(sx + 7f), y(sy)), x(3f), StrokeCap.Round)
        }
    }
}
