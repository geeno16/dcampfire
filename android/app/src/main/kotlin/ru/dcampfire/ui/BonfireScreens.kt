package ru.dcampfire.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.net.toUri

internal fun openAlbum(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Не удалось открыть альбом.", Toast.LENGTH_SHORT).show()
    }
}

@Composable
internal fun LeaveBonfireDialog(onDismiss: () -> Unit, onConfirm: () -> Unit, modifier: Modifier = Modifier) {
    Confirm(
        "Покинуть костёр?",
        "Чат исчезнет из ваших костров. В закрытый можно вернуться только по приглашению.",
        onDismiss,
        onConfirm,
        modifier,
    )
}

@Composable
internal fun DeleteBonfireButton(enabled: Boolean, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    var deleting by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = { deleting = true },
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
    ) {
        Text("Удалить костёр", color = ErrorColor)
    }
    if (deleting) {
        Confirm(
            "Удалить костёр?",
            "Костёр и вся его переписка будут удалены для всех участников.",
            { deleting = false },
            {
                deleting = false
                onDelete()
            },
        )
    }
}
