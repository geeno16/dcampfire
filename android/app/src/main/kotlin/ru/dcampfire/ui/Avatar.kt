package ru.dcampfire.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.dcampfire.client.CampfireClient

@Composable
fun Avatar(
    api: CampfireClient,
    nickname: String,
    path: String?,
    modifier: Modifier = Modifier,
    ring: Color = Orange,
    fill: Color = Color(0xFF352B20),
    initialsSize: TextUnit = 16.sp,
) {
    val bitmap by produceState<ImageBitmap?>(null, api, path) {
        value = null
        value = path?.let { loadAvatar(api, it) }
    }
    Box(
        modifier.size(48.dp).drawBehind {
            if (ring.alpha > 0f) {
                val radius = size.minDimension * .71f
                drawCircle(
                    Brush.radialGradient(
                        listOf(ring.copy(alpha = ring.alpha * .38f), Color.Transparent),
                        center,
                        radius,
                    ),
                    radius,
                    center,
                )
            }
        }.clip(CircleShape).background(fill).border(2.dp, ring, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                image,
                "Аватар $nickname",
                Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            val parts = nickname.split('_', '-', ' ').filter { it.isNotEmpty() }
            val initials = if (parts.size > 1) parts.take(2).joinToString("") { it.take(1) } else nickname.take(2)
            Text(
                initials.uppercase(),
                fontWeight = FontWeight.Bold,
                color = Cream,
                fontSize = initialsSize,
            )
        }
    }
}

private const val AVATAR_SAMPLE_SIZE = 256

private suspend fun loadAvatar(api: CampfireClient, path: String): ImageBitmap? = withContext(Dispatchers.IO) {
    try {
        val bytes = api.avatar(path)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val options = BitmapFactory.Options().apply {
            inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / AVATAR_SAMPLE_SIZE)
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
