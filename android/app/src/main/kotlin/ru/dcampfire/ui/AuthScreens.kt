package ru.dcampfire.ui

import android.util.Patterns
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import ru.dcampfire.AppState
import ru.dcampfire.api.models.LimitsRead

@Composable
internal fun LoginScreen(
    state: AppState,
    onLogin: (String, String) -> Unit,
    onRegister: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var email by rememberSaveable { mutableStateOf(state.email) }
    var password by remember { mutableStateOf("") }
    Page(
        "",
        modifier = modifier,
        footer = {
            Primary("Войти", enabled = !state.busy && email.isNotBlank() && password.isNotEmpty()) {
                onLogin(email, password)
            }
            TextButton(
                onClick = onRegister,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("Нет аккаунта? Зарегистрироваться")
            }
        },
    ) {
        Spacer(Modifier.height(34.dp))
        Fire(Modifier.size(116.dp).align(Alignment.CenterHorizontally))
        Text(
            "КОСТЁР",
            Modifier.align(Alignment.CenterHorizontally),
            color = Orange,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "С возвращением",
            Modifier.align(Alignment.CenterHorizontally),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            "Ваши костры всё ещё горят",
            Modifier.align(Alignment.CenterHorizontally),
            color = Muted,
        )
        Spacer(Modifier.height(12.dp))
        Field(
            email,
            { email = it },
            "Адрес почты",
            error = state.fields["email"],
            keyboard = KeyboardType.Email,
        )
        Field(password, { password = it }, "Пароль", password = true)
    }
}

@Composable
internal fun RegisterScreen(
    state: AppState,
    onRegister: (String, String, String) -> Unit,
    onValidation: (Map<String, String>) -> Unit,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var nickname by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf(state.email) }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var consent by rememberSaveable { mutableStateOf(false) }
    Page(
        "",
        modifier = modifier,
        footer = {
            Primary("Зарегистрироваться", enabled = consent && !state.busy) {
                val errors = registrationErrors(nickname, email, password, repeat, state.limits)
                if (errors.isEmpty()) {
                    onRegister(nickname, email, password)
                } else {
                    onValidation(errors)
                }
            }
            TextButton(
                onClick = onLogin,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("Уже есть аккаунт? Войти")
            }
        },
    ) {
        RegistrationHeader()
        Field(nickname, { nickname = it }, "Псевдоним", error = state.fields["nickname"])
        Field(
            email,
            { email = it },
            "Адрес почты",
            error = state.fields["email"],
            keyboard = KeyboardType.Email,
        )
        Field(password, { password = it }, "Пароль", error = state.fields["password"], password = true)
        Field(repeat, { repeat = it }, "Повторите пароль", error = state.fields["repeat"], password = true)
        Row(
            modifier = Modifier.fillMaxWidth().clickable { consent = !consent },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(consent, { consent = it })
            Text(
                "Согласен на обработку персональных данных для регистрации и общения в приложении.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        LegalLinks()
    }
}

@Composable
private fun RegistrationHeader(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Fire(Modifier.size(24.dp))
            Text("КОСТЁР", color = Orange, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Разжечь свой\nпервый костёр",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
        )
        Text("Истории в кругу до пяти человек. Без ленты, без чужих.", color = Muted)
        Spacer(Modifier.height(4.dp))
    }
}

private val DefaultNicknameLength = 3..20
private const val DEFAULT_PASSWORD_MIN_LENGTH = 8
private const val PASSWORD_MAX_LENGTH = 128

private fun registrationErrors(
    nickname: String,
    email: String,
    password: String,
    repeat: String,
    limits: LimitsRead?,
): Map<String, String> {
    val nicknameRange =
        limits?.let { it.nicknameMinLength..it.nicknameMaxLength } ?: DefaultNicknameLength
    val passwordRange = (limits?.passwordMinLength ?: DEFAULT_PASSWORD_MIN_LENGTH)..PASSWORD_MAX_LENGTH
    val trimmedNickname = nickname.trim()
    val nicknameLength = Character.codePointCount(trimmedNickname, 0, trimmedNickname.length)
    val passwordLength = Character.codePointCount(password, 0, password.length)
    return buildMap {
        if (nicknameLength !in nicknameRange) {
            put(
                "nickname",
                "Псевдоним: от ${nicknameRange.first} до ${nicknameRange.last} символов.",
            )
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            put("email", "Введите корректный адрес почты.")
        }
        if (passwordLength !in passwordRange) {
            put(
                "password",
                "Пароль: от ${passwordRange.first} до ${passwordRange.last} символов.",
            )
        }
        if (password != repeat) put("repeat", "Пароли не совпадают.")
    }
}

@Composable
fun secondsUntil(timestamp: Long): Int {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timestamp) {
        do {
            now = System.currentTimeMillis()
            delay(200.milliseconds)
        } while (now < timestamp)
    }
    return ((timestamp - now + 999) / 1000).coerceAtLeast(0).toInt()
}

@Composable
private fun AccountSteps(step: Int?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(
            onClick = onBack,
            contentPadding = PaddingValues(0.dp),
            modifier =
                Modifier.size(42.dp).background(NightPanel, CircleShape).semantics {
                    contentDescription = "Назад"
                },
        ) {
            Text("‹", style = MaterialTheme.typography.headlineSmall)
        }
        if (step != null) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { index ->
                    Spacer(
                        Modifier.weight(1f)
                            .height(3.dp)
                            .background(if (index < step) Cream else NightPanel, CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
internal fun VerifyScreen(
    state: AppState,
    onVerify: (String) -> Unit,
    onResend: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var code by rememberSaveable { mutableStateOf("") }
    val remaining = secondsUntil(state.resendAt)
    Page(
        "",
        modifier = modifier,
        footer = {
            Primary("Подтвердить", enabled = code.length == 6 && !state.busy) { onVerify(code) }
            TextButton(
                onClick = onResend,
                enabled = remaining == 0 && !state.busy,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(
                    if (remaining == 0) {
                        "Отправить код повторно"
                    } else {
                        "Повторная отправка через $remaining с"
                    },
                )
            }
        },
    ) {
        AccountSteps(2, onBack)
        Spacer(Modifier.height(8.dp))
        Text(
            "Письмо уже летит",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
        )
        val minutes = (state.limits?.emailCodeTtlSeconds ?: 600) / 60
        Text(
            "Код из 6 цифр отправлен на ${state.email}. Он действует $minutes минут.",
            color = Muted,
        )
        CodeEntry(code, { code = it }, state.fields["code"])
    }
}

@Composable
private fun CodeEntry(code: String, update: (String) -> Unit, error: String?, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BasicTextField(
            value = code,
            onValueChange = { update(it.filter { digit -> digit in '0'..'9' }.take(6)) },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Код из письма" },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            decorationBox = { input ->
                Box(Modifier.fillMaxWidth()) {
                    Box(Modifier.matchParentSize().alpha(0f)) { input() }
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        repeat(6) { index ->
                            val shape = RoundedCornerShape(16.dp)
                            val stroke =
                                if (error != null) {
                                    ErrorColor
                                } else {
                                    Cream.copy(alpha = if (index == code.length) .9f else .24f)
                                }
                            Box(
                                Modifier.weight(1f)
                                    .height(56.dp)
                                    .background(NightPanel, shape)
                                    .border(1.dp, stroke, shape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    code.getOrNull(index)?.toString().orEmpty(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            },
        )
        error?.let { Text(it, color = ErrorColor, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
internal fun TopicScreen(
    state: AppState,
    onSave: (List<Int>) -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var chosen by
        remember(state.data.profile?.id) {
            mutableStateOf(state.data.profile?.topics.orEmpty().map { it.id })
        }
    val max = state.limits?.userTopicsMax ?: 10
    Page(
        "",
        modifier = modifier,
        footer = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Выбрано тем", color = Muted, style = MaterialTheme.typography.bodySmall)
                Text(
                    "${chosen.size} / $max",
                    color = Cream,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.height(8.dp))
            Primary("К кострам", enabled = !state.busy) { onSave(chosen) }
        },
    ) {
        AccountSteps(if (state.onboarding) 3 else null, onBack)
        Spacer(Modifier.height(8.dp))
        Text(
            "О чём хочется\nговорить у огня?",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
        )
        Text("По этим темам подберём костры. До $max, потом можно поменять.", color = Muted)
        Topics(state.data.topics, chosen, max, { chosen = it }, showCount = false)
        if (state.data.topics.isEmpty()) {
            TextButton(onClick = onRefresh) { Text("Загрузить темы") }
        }
    }
}
