package ru.dcampfire.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ru.dcampfire.AppState
import ru.dcampfire.api.models.BonfireDetail
import ru.dcampfire.api.models.LimitsRead
import ru.dcampfire.client.CampfireClient

@Composable
internal fun EditScreen(
    state: AppState,
    api: CampfireClient,
    onBack: () -> Unit,
    onLookupAlbum: (String) -> Unit,
    onSave: (String, String, List<Int>, String, Boolean) -> Unit,
    onValidation: (Map<String, String>) -> Unit,
    onInvite: (String) -> Unit,
    onCancelInvitation: (Long) -> Unit,
    onDelete: () -> Unit,
    onRemoveMember: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val detail = state.selected.takeUnless { state.creating }
    val saved = rememberSaveable(state.creating, detail?.id, saver = BonfireDraftSaver) { BonfireDraft(detail) }
    var draft by rememberSaveable(state.creating, detail?.id, stateSaver = BonfireDraftSaver) { mutableStateOf(saved) }
    var submitted by rememberSaveable(state.creating, detail?.id, stateSaver = BonfireDraftSaver) {
        mutableStateOf(saved)
    }
    var validationAttempt by remember { mutableIntStateOf(0) }
    var confirmExit by rememberSaveable(state.creating, detail?.id) { mutableStateOf(false) }
    val changed = BonfireField.entries.filterTo(mutableSetOf()) {
        detail != null && it.value(draft) != it.value(saved)
    }
    val requestExit: () -> Unit = {
        if (!state.busy) {
            if (changed.isEmpty()) onBack() else confirmExit = true
        }
    }
    BackHandler(onBack = requestExit)
    val submit: () -> Unit = {
        submitted = draft
        validationAttempt++
        val errors = bonfireErrors(draft, state.limits)
        if (errors.isEmpty()) {
            onSave(draft.name, draft.color, draft.topics, draft.url, draft.isOpen)
        } else {
            onValidation(errors)
        }
    }
    val lookup: (String) -> Unit = {
        submitted = draft
        validationAttempt++
        onLookupAlbum(it)
    }
    val editable = !state.busy && (state.creating || detail != null)
    Page("Ваш костёр", modifier, onBack = requestExit) {
        BonfireEditorForm(
            state, detail, draft, submitted, changed, validationAttempt, editable, { draft = it }, lookup,
        )
        if (detail != null) {
            val membersModifier = Modifier.padding(bottom = 36.dp)
            BonfireMembersEditor(state, detail, api, onInvite, onCancelInvitation, onRemoveMember, membersModifier)
        }
        Primary("Сохранить", enabled = editable, onClick = submit)
        if (detail != null) {
            DeleteBonfireButton(enabled = editable, onDelete = onDelete)
        }
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Выйти без сохранения?") },
            text = { Text("Несохранённые изменения будут потеряны.") },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Продолжить редактирование") } },
            confirmButton = { TextButton(onClick = onBack) { Text("Выйти", color = ErrorColor) } },
        )
    }
}

@Serializable
private data class BonfireDraft(
    val name: String,
    val color: String,
    val topics: List<Int>,
    val url: String,
    val isOpen: Boolean,
) {
    constructor(detail: BonfireDetail?) : this(
        detail?.name.orEmpty(),
        detail?.color ?: "orange",
        detail?.topics.orEmpty().map { it.id },
        detail?.album?.url.orEmpty(),
        detail?.isOpen ?: true,
    )
}

private val BonfireDraftSaver = Saver<BonfireDraft, String>(
    save = { Json.encodeToString(it) },
    restore = { Json.decodeFromString(it) },
)

private enum class BonfireField(val key: String, val value: (BonfireDraft) -> Any) {
    NAME("name", { it.name }),
    COLOR("color", { it.color }),
    TOPICS("topic_ids", { it.topics.toSet() }),
    ALBUM("album_url", { it.url }),
    ACCESS("is_open", { it.isOpen }),
    ;

    fun errorText(errors: Map<String, String>): String? = errors[key] ?: errors["url"].takeIf { this == ALBUM }
}

internal fun hasBonfireFieldError(fields: Map<String, String>, message: String): Boolean =
    BonfireField.entries.any { it.errorText(fields) == message }

@Composable
private fun BonfireEditorForm(
    state: AppState,
    detail: BonfireDetail?,
    draft: BonfireDraft,
    submitted: BonfireDraft,
    changed: Set<BonfireField>,
    validationAttempt: Int,
    editable: Boolean,
    onChange: (BonfireDraft) -> Unit,
    onLookupAlbum: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val errors = BonfireField.entries.associateWith { field ->
        field.errorText(state.fields).takeIf { field.value(draft) == field.value(submitted) }
    }
    val requesters = remember { BonfireField.entries.associateWith { BringIntoViewRequester() } }
    LaunchedEffect(state.fields, validationAttempt) {
        val firstError = BonfireField.entries.firstOrNull { errors[it] != null }
        requesters[firstError]?.bringIntoView()
    }
    val colors = state.data.config?.colors?.map { it.key } ?: FireColorNames.keys.toList()
    val maxTopics = state.limits?.bonfireTopicsMax ?: DEFAULT_BONFIRE_TOPICS_MAX
    val maxNameLength = state.limits?.bonfireNameMaxLength ?: DefaultBonfireNameLength.last
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BonfireFieldGroup(BonfireField.NAME, changed, errors, requesters) {
            BonfireNameField(draft.name, maxNameLength, editable) { onChange(draft.copy(name = it)) }
        }
        BonfireFieldGroup(BonfireField.COLOR, changed, errors, requesters) {
            BonfireColorPicker(colors, draft.color, editable, onColor = { onChange(draft.copy(color = it)) })
        }
        BonfireFieldGroup(BonfireField.TOPICS, changed, errors, requesters) {
            SectionLabel("Темы", value = "${draft.topics.size} / $maxTopics")
            Topics(
                state.data.topics,
                draft.topics,
                maxTopics,
                { onChange(draft.copy(topics = it)) },
                showCount = false,
                enabled = editable,
            )
        }
        BonfireFieldGroup(BonfireField.ALBUM, changed, errors, requesters) {
            BonfireAlbumField(
                state,
                detail,
                draft.url,
                editable,
                onUrl = { onChange(draft.copy(url = it)) },
                onLookupAlbum = onLookupAlbum,
            )
        }
        BonfireFieldGroup(BonfireField.ACCESS, changed, errors, requesters) {
            BonfireAccess(draft.isOpen, editable, onAccess = { onChange(draft.copy(isOpen = it)) })
        }
    }
}

@Composable
private fun BonfireNameField(name: String, maxLength: Int, enabled: Boolean, onName: (String) -> Unit) {
    Field(
        name,
        onName,
        "Название",
        enabled = enabled,
        action = {
            Text(
                "${name.codePointCount(0, name.length)} / $maxLength",
                Modifier.padding(horizontal = 12.dp),
                color = Muted,
                style = MaterialTheme.typography.labelSmall,
            )
        },
    )
}

@Composable
private fun BonfireFieldGroup(
    field: BonfireField,
    changed: Set<BonfireField>,
    errors: Map<BonfireField, String?>,
    requesters: Map<BonfireField, BringIntoViewRequester>,
    content: @Composable () -> Unit,
) {
    val message = errors[field]
    val modified = field in changed
    val outline = when {
        message != null -> ErrorColor
        modified -> Orange
        else -> Color.Transparent
    }
    Column(
        Modifier.fillMaxWidth()
            .bringIntoViewRequester(requesters.getValue(field))
            .border(1.dp, outline, RoundedCornerShape(16.dp))
            .semantics { if (message != null) error(message) }
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
        if (message != null) Text(message, color = ErrorColor, style = MaterialTheme.typography.bodySmall)
        if (modified) Text("Не сохранено", color = Orange, style = MaterialTheme.typography.bodySmall)
    }
}

private val AlbumUrl = Regex("https?://music\\.yandex\\.(ru|com|by|kz|uz)/album/[0-9]+.*")

private val DefaultBonfireNameLength = 3..40
private const val DEFAULT_BONFIRE_TOPICS_MAX = 5

private fun bonfireErrors(draft: BonfireDraft, limits: LimitsRead?): Map<String, String> {
    val name = draft.name.trim()
    val url = draft.url.trim()
    val minNameLength = limits?.bonfireNameMinLength ?: DefaultBonfireNameLength.first
    val maxNameLength = limits?.bonfireNameMaxLength ?: DefaultBonfireNameLength.last
    val maxTopics = limits?.bonfireTopicsMax ?: DEFAULT_BONFIRE_TOPICS_MAX
    val nameLength = Character.codePointCount(name, 0, name.length)
    return buildMap {
        when {
            name.isEmpty() -> put("name", "Введите название костра.")

            nameLength !in minNameLength..maxNameLength ->
                put(
                    "name",
                    "Название костра должно содержать от $minNameLength до $maxNameLength символов.",
                )
        }
        if (draft.topics.size > maxTopics) {
            put("topic_ids", "Можно выбрать не больше $maxTopics тем.")
        }
        if (url.isNotEmpty() && !AlbumUrl.matches(url)) {
            put("album_url", "Нужна ссылка вида https://music.yandex.ru/album/123.")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BonfireColorPicker(
    colors: List<String>,
    color: String,
    enabled: Boolean,
    onColor: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Цвет костра")
        Column(
            Modifier.fillMaxWidth()
                .background(Panel.copy(alpha = .77f), RoundedCornerShape(24.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FireTile(fireColor(color), Modifier.size(94.dp))
                Column {
                    Text(FireColorNames[color].orEmpty(), fontWeight = FontWeight.Bold)
                    Text(
                        "Так костёр горит в чате и на карточке",
                        color = Muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp), maxItemsInEachRow = 5) {
                colors.forEach { key ->
                    val selected = key == color
                    Box(
                        Modifier.size(47.dp)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(fireColor(key), CircleShape)
                            .border(
                                if (selected) 2.dp else 0.dp,
                                if (selected) Cream else Color.Transparent,
                                CircleShape,
                            )
                            .clickable(enabled = enabled) { onColor(key) }
                            .semantics { contentDescription = FireColorNames[key] ?: key },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Text("✓", color = Ink)
                    }
                }
            }
        }
    }
}

@Composable
private fun BonfireAlbumField(
    state: AppState,
    detail: BonfireDetail?,
    url: String,
    enabled: Boolean,
    onUrl: (String) -> Unit,
    onLookupAlbum: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var lookupUrl by remember(detail?.id) { mutableStateOf(detail?.album?.url.orEmpty()) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Альбом", value = "необязательно")
        Field(
            url,
            onUrl,
            "Ссылка на Яндекс Музыку",
            enabled = enabled,
        )
        TextButton(
            onClick = {
                lookupUrl = url
                onLookupAlbum(url)
            },
            enabled = url.isNotBlank() && enabled,
        ) {
            Text("Проверить альбом")
        }
        val preview = if (url == lookupUrl) state.albumPreview else null
        val savedTitle = detail?.album?.takeIf { it.url == url }?.title
        (preview ?: savedTitle)?.let { album ->
            Text(
                "♫  $album",
                Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(14.dp),
                color = Cream,
            )
        }
    }
}

@Composable
private fun BonfireAccess(
    isOpen: Boolean,
    enabled: Boolean,
    onAccess: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Доступ")
        SegmentedTabs("Открытый", "Закрытый", isOpen, containerColor = Panel, enabled = enabled, selectFirst = onAccess)
        Text(
            if (isOpen) {
                "Виден в подборе. Подсесть может любой, пока есть места."
            } else {
                "Вход только по приглашению."
            },
            color = Muted,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

private val FireColorNames =
    mapOf(
        "orange" to "Оранжевый",
        "red" to "Красный",
        "yellow" to "Жёлтый",
        "green" to "Зелёный",
        "teal" to "Бирюзовый",
        "blue" to "Голубой",
        "purple" to "Фиолетовый",
        "pink" to "Розовый",
    )

@Composable
internal fun SectionLabel(title: String, modifier: Modifier = Modifier, value: String? = null) {
    Row(
        modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, fontWeight = FontWeight.Bold)
        value?.let { Text(it, color = Muted, style = MaterialTheme.typography.bodySmall) }
    }
}
