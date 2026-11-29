package ru.dcampfire.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private val CrescentPixels =
    listOf("  ### ", " ##   ", "##    ", "#     ", "#     ", "##    ", " ##   ", "  ### ")

@Composable
fun NightBackground(
    modifier: Modifier = Modifier,
    moonX: Float = .66f,
    moonY: Float = .06f,
    embers: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier.fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF191F35),
                    .35f to Color(0xFF171A2C),
                    .58f to Color(0xFF0C0B09),
                    1f to Color(0xFF0C0B08),
                ),
            ),
    ) {
        NightSky(moonX, moonY, embers)
        content()
    }
}

@Composable
private fun NightSky(moonX: Float, moonY: Float, embers: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        if (embers) drawEmbers()
        repeat(44) { i ->
            val starSize = (if (i % 6 == 0) 1.4.dp else .7.dp).toPx()
            drawRect(
                Cream.copy(alpha = .19f + (i % 4) * .09f),
                Offset(
                    ((i * 71 + 13) % 101) / 101f * size.width,
                    ((i * 29 + 7) % 97) / 97f * size.height * .67f,
                ),
                Size(starSize, starSize),
            )
        }
        drawMoon(moonX, moonY)
    }
}

private const val EMBER_GLOW_X = .54f
private const val EMBER_GLOW_Y = .98f
private const val EMBER_GLOW_RADIUS = .67f
private const val EMBER_COUNT = 8
private const val EMBER_STYLES = 3
private const val EMBER_BASE_ALPHA = .24f
private const val EMBER_ALPHA_STEP = .19f
private const val EMBER_START_X = .17f
private const val EMBER_SPACING = 61
private const val EMBER_WIDTH = 67
private const val WIDTH_PERCENT = 100f
private const val EMBER_START_Y = .69f
private const val EMBER_STEP_Y = .029f
private val LargeEmber = 1.1.dp
private val SmallEmber = .55.dp
private val EmberGlowColor = Color(0xFF351D0D)
private val MoonPixel = 2.9.dp
private val MoonHalo = 24.dp
private const val MOON_HALO_ALPHA = .24f
private const val MOON_CENTER_X = 2.5f
private const val MOON_CENTER_Y = 3.5f

private fun DrawScope.drawEmbers() {
    val glow = Offset(size.width * EMBER_GLOW_X, size.height * EMBER_GLOW_Y)
    val radius = size.width * EMBER_GLOW_RADIUS
    drawCircle(
        Brush.radialGradient(
            listOf(EmberGlowColor, Color.Transparent),
            glow,
            radius,
        ),
        radius,
        glow,
    )
    repeat(EMBER_COUNT) { i ->
        drawCircle(
            Orange.copy(alpha = EMBER_BASE_ALPHA + (i % EMBER_STYLES) * EMBER_ALPHA_STEP),
            (if (i % EMBER_STYLES == 0) LargeEmber else SmallEmber).toPx(),
            Offset(
                (EMBER_START_X + ((i * EMBER_SPACING) % EMBER_WIDTH) / WIDTH_PERCENT) * size.width,
                (EMBER_START_Y + i * EMBER_STEP_Y) * size.height,
            ),
        )
    }
}

private fun DrawScope.drawMoon(moonX: Float, moonY: Float) {
    val moon = Offset(size.width * moonX, size.height * moonY)
    val pixel = MoonPixel.toPx()
    val halo = MoonHalo.toPx()
    drawCircle(
        Brush.radialGradient(
            listOf(Cream.copy(alpha = MOON_HALO_ALPHA), Color.Transparent),
            moon,
            halo,
        ),
        halo,
        moon,
    )
    CrescentPixels.forEachIndexed { row, line ->
        line.forEachIndexed { column, character ->
            if (character == '#') {
                drawRect(
                    Cream,
                    moon + Offset((column - MOON_CENTER_X) * pixel, (row - MOON_CENTER_Y) * pixel),
                    Size(pixel, pixel),
                )
            }
        }
    }
}

@Composable
fun Fire(modifier: Modifier = Modifier, color: Color = Orange) {
    val transition = rememberInfiniteTransition(label = "fire")
    val glow by
        transition.animateFloat(
            .12f,
            .23f,
            infiniteRepeatable(tween(1400), RepeatMode.Reverse),
            label = "glow",
        )
    Canvas(modifier.semantics { contentDescription = "Костёр" }) {
        val unit = minOf(size.width / 12, size.height / 15)
        val origin = Offset((size.width - unit * 10) / 2, (size.height - unit * 13) / 2)
        drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = glow), Color.Transparent)),
            size.minDimension / 2,
            center,
        )
        val rows =
            listOf(
                "    1     ",
                "    11    ",
                "   111    ",
                "   121    ",
                "  1221    ",
                " 112211   ",
                " 1222211  ",
                "112332211 ",
                "1223332211",
                "1223333221",
                " 12333221 ",
                "  122221  ",
            )
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                val c =
                    when (ch) {
                        '1' -> color
                        '2' -> lerp(color, Cream, .45f)
                        '3' -> lerp(color, Color.White, .79f)
                        else -> null
                    }
                if (c != null) {
                    drawRect(c, origin + Offset(unit * x, unit * y), Size(unit + .4f, unit + .4f))
                }
            }
        }
        drawRect(Color(0xFF6E4635), origin + Offset(unit, unit * 12), Size(unit * 8, unit))
        drawRect(Color(0xFFAA7650), origin + Offset(unit * 2, unit * 13), Size(unit * 6, unit))
    }
}

private val FireColors =
    mapOf(
        "red" to Color(0xFFE5534B),
        "yellow" to Color(0xFFF2C94C),
        "green" to Color(0xFF5CC76A),
        "teal" to Color(0xFF3FCFBE),
        "blue" to Color(0xFF4F9DF0),
        "purple" to Color(0xFFB07CF2),
        "pink" to Color(0xFFF06FB5),
    )

fun fireColor(key: String): Color = FireColors[key] ?: Orange

@Composable
fun FireTile(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(56.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(Brush.radialGradient(listOf(color.copy(alpha = .18f), Color(0xFF17120E)))),
        contentAlignment = Alignment.Center,
    ) {
        Fire(Modifier.fillMaxSize().padding(8.dp), color)
    }
}
