package ru.dcampfire.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
internal fun DiscoveryStatus(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(26.dp)

    Box(modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 420.dp)
                .fillMaxWidth()
                .border(1.dp, Cream.copy(alpha = .12f), shape)
                .background(
                    Brush.verticalGradient(
                        listOf(NightPanel.copy(alpha = .88f), NightPanel.copy(alpha = .38f)),
                    ),
                    shape,
                )
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DiscoveryCampfire()
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Пока нет костров",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                Text(
                    "Здесь появятся открытые костры со свободными местами.",
                    color = Muted,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
            OutlinedButton(onClick = onRefresh, enabled = !refreshing) {
                Text("Обновить список")
            }
        }
    }
}
private val DiscoveryCampfirePixels =
    listOf(
        "............+....",
        "....+............",
        ".........#.......",
        "........##.......",
        "........###......",
        "......#.###+.....",
        ".....#####+#.....",
        ".....####+###....",
        ".....###+#++#....",
        "......#++++#.....",
        ".......####......",
        ".................",
        "....===....===...",
        "......======.....",
        "....===....===...",
    )

@Composable
private fun DiscoveryCampfire(modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = 112.dp, height = 82.dp)) {
        val glow = center + Offset(0f, 5.dp.toPx())
        val radius = 40.dp.toPx()
        drawCircle(
            brush = Brush.radialGradient(listOf(Orange.copy(alpha = .25f), Color.Transparent), glow, radius),
            radius = radius,
            center = glow,
        )
        val pixel = 3.4.dp.toPx()
        val top = center.y - DiscoveryCampfirePixels.size * pixel / 2
        DiscoveryCampfirePixels.forEachIndexed { row, line ->
            val left = center.x - line.length * pixel / 2
            line.forEachIndexed pixel@{ column, mark ->
                val color =
                    when (mark) {
                        '#' -> Orange
                        '+' -> Cream
                        '=' -> Orange.copy(alpha = .48f)
                        else -> return@pixel
                    }
                drawRect(color, Offset(left + column * pixel, top + row * pixel), Size(pixel, pixel))
            }
        }
    }
}
