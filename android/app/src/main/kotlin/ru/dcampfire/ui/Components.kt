package ru.dcampfire.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dcampfire.api.models.TopicRead

val Cream = Color(0xFFE7D7BD)
val Muted = Color(0xFFC4B8AD)
val Panel = Color(0xFF221B17)
val NightPanel = Color(0xFF2C2936)
val Ink = Color(0xFF221911)
val Orange = Color(0xFFF7A061)
val ErrorColor = Color(0xFFFFB4AB)
internal val RussianInputLocales = LocaleList("ru")
private val BaseTypography = Typography()
private val CampfireTypography =
    BaseTypography.copy(
        headlineMedium =
            BaseTypography.headlineMedium.copy(
                fontSize = 30.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-.6).sp,
                textGeometricTransform = TextGeometricTransform(scaleX = 1.18f),
            ),
        titleLarge =
            BaseTypography.titleLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-.4).sp,
                textGeometricTransform = TextGeometricTransform(scaleX = 1.06f),
            ),
    )

@Composable
fun CampfireTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        typography = CampfireTypography,
        colorScheme =
            darkColorScheme(
                primary = Cream,
                onPrimary = Ink,
                secondary = Orange,
                background = Color(0xFF101018),
                onBackground = Color(0xFFF7F0E7),
                surface = Panel,
                onSurface = Color(0xFFF7F0E7),
                onSurfaceVariant = Muted,
                error = ErrorColor,
            ),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
        ) {
            content()
        }
    }
}

@Composable
fun Page(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().imePadding().padding(horizontal = 20.dp)) {
        Column(
            Modifier.weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (title.isNotEmpty() || onBack != null) Header(title, onBack = onBack)
            content()
        }
        if (footer != null) {
            footer()
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun Header(title: String, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            TextButton(
                onClick = onBack,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(42.dp).background(NightPanel, CircleShape),
            ) {
                Text(
                    "‹",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { contentDescription = "Назад" },
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Text(
            title,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun Primary(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    ActionPill(label, onClick, modifier.fillMaxWidth().heightIn(min = 54.dp), enabled)

@Composable
fun ActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = Cream,
    contentColor: Color = Ink,
) {
    Button(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 42.dp),
        enabled = enabled,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        colors =
            ButtonDefaults.buttonColors(
                disabledContainerColor = Panel,
                disabledContentColor = Muted,
                containerColor = containerColor,
                contentColor = contentColor,
            ),
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SegmentedTabs(
    first: String,
    second: String,
    firstSelected: Boolean,
    modifier: Modifier = Modifier,
    containerColor: Color = NightPanel,
    enabled: Boolean = true,
    selectFirst: (Boolean) -> Unit,
) {
    Row(
        modifier.fillMaxWidth()
            .clip(CircleShape)
            .background(containerColor)
            .padding(4.dp)
            .selectableGroup(),
    ) {
        listOf(first to true, second to false).forEach { (label, isFirst) ->
            val selected = firstSelected == isFirst
            Box(
                Modifier.weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .background(if (selected) Cream else Color.Transparent)
                    .selectable(selected, enabled = enabled, role = Role.Tab, onClick = { selectFirst(isFirst) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (selected) Ink else Muted,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
fun Field(
    value: String,
    onValue: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    password: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
    action: (@Composable () -> Unit)? = null,
) {
    var showPassword by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    val container = Color(0x6064524C)
    Column(modifier.fillMaxWidth()) {
        val outline = if (error == null) Modifier else Modifier.border(1.dp, ErrorColor.copy(alpha = .65f), shape)
        TextField(
            value,
            onValue,
            Modifier.fillMaxWidth().then(outline),
            enabled = enabled,
            singleLine = true,
            label = { Text(label) },
            shape = shape,
            isError = error != null,
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = if (password) KeyboardType.Password else keyboard,
                    hintLocales = RussianInputLocales.takeIf { keyboard == KeyboardType.Text },
                ),
            visualTransformation =
                if (password && !showPassword) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
            trailingIcon = if (password && value.isNotEmpty()) {
                { PasswordActions(showPassword, { showPassword = !showPassword }, action = action) }
            } else {
                action
            },
            colors =
                TextFieldDefaults.colors(
                    unfocusedContainerColor = container,
                    focusedContainerColor = container,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    errorContainerColor = Color(0x604F3029),
                    errorIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    unfocusedLabelColor = Muted,
                    focusedLabelColor = Cream,
                ),
        )
        error?.let {
            Text(
                it,
                Modifier.padding(start = 16.dp, top = 4.dp),
                color = ErrorColor,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun PasswordActions(
    visible: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val toggleLabel = if (visible) "Скрыть пароль" else "Показать пароль"
        IconButton(onClick = onToggle, modifier = Modifier.semantics { contentDescription = toggleLabel }) {
            Text(if (visible) "○" else "◉", color = Muted)
        }
        action?.invoke()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Topics(
    topics: List<TopicRead>,
    selected: List<Int>,
    max: Int,
    onChange: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
    showCount: Boolean = true,
    showCheck: Boolean = false,
    enabled: Boolean = true,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            topics.forEach { topic ->
                val checked = topic.id in selected
                ActionPill(
                    label = if (checked && showCheck) "✓  ${topic.name}" else topic.name,
                    modifier = Modifier.semantics { this.selected = checked },
                    enabled = enabled && (checked || selected.size < max),
                    containerColor = if (checked) Cream else Panel,
                    contentColor = if (checked) Ink else Cream,
                    onClick = {
                        onChange(if (checked) selected - topic.id else selected + topic.id)
                    },
                )
            }
        }
        if (showCount) {
            Text(
                "Выбрано тем: ${selected.size} / $max",
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun Confirm(title: String, text: String, onDismiss: () -> Unit, onConfirm: () -> Unit, modifier: Modifier = Modifier) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Подтвердить", color = ErrorColor) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}
