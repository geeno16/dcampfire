package ru.dcampfire.data

import ru.dcampfire.api.models.Problem

private val ProblemMessages = mapOf(
    "UNAUTHORIZED" to "Сессия закончилась. Войдите снова.",
    "INVALID_CREDENTIALS" to "Неверная почта или пароль.",
    "EMAIL_NOT_VERIFIED" to "Сначала подтвердите почту.",
    "ACCOUNT_SUSPENDED" to "Доступ к аккаунту ограничен. Обратитесь в поддержку.",
    "EMAIL_TAKEN" to "Этот адрес почты уже зарегистрирован.",
    "NICKNAME_TAKEN" to "Этот псевдоним уже занят.",
    "CODE_EXPIRED" to "Код устарел. Запросите новый.",
    "CODE_ATTEMPTS_EXCEEDED" to "Попытки закончились. Запросите новый код.",
    "WRONG_PASSWORD" to "Неверный текущий пароль.",
    "BONFIRE_FULL" to "В костре нет свободных мест.",
    "BONFIRE_LIMIT_REACHED" to "Достигнут лимит костров. Сначала покиньте один из них.",
    "BONFIRE_NOT_FOUND" to "Костёр удалён или больше вам недоступен.",
    "FORBIDDEN" to "Это действие доступно только хозяину костра.",
    "USER_NOT_FOUND" to "Пользователь с таким псевдонимом не найден.",
    "MEMBER_NOT_FOUND" to "Этот участник уже покинул костёр.",
    "INVITATION_NOT_FOUND" to "Приглашение уже недоступно.",
    "INVITATION_UNAVAILABLE" to "Этому пользователю нельзя отправить приглашение.",
    "OWN_CONTENT" to "Это действие недоступно для вашего контента или профиля.",
    "ALREADY_MEMBER" to "Пользователь уже в этом костре.",
    "ALREADY_INVITED" to "Приглашение уже отправлено.",
    "OWNER_CANNOT_LEAVE" to "Хозяин может удалить костёр в его настройках.",
    "ALBUM_NOT_FOUND" to "Альбом не найден. Проверьте ссылку.",
    "ALBUM_LOOKUP_FAILED" to "Яндекс Музыка сейчас недоступна. Попробуйте позже.",
    "EMAIL_SEND_FAILED" to "Не удалось отправить письмо. Попробуйте позже.",
    "TOPIC_NOT_FOUND" to "Список тем изменился. Обновите экран.",
    "VALIDATION_FAILED" to "Проверьте заполненные поля.",
)

fun errorText(p: Problem): String = when (p.code) {
    "CODE_INVALID" ->
        if (p.attemptsLeft == 0) {
            "Попытки закончились. Запросите новый код."
        } else {
            "Неверный код." + (p.attemptsLeft?.let { " Осталось попыток: $it." } ?: "")
        }

    "RESEND_TOO_EARLY" ->
        p.retryAfter?.let { "Новый код можно запросить через $it с." }
            ?: "Подождите перед повторным запросом кода."

    "PAUSE_ACTIVE" ->
        p.retryAfter?.let { "Следующее сообщение можно отправить через $it с." }
            ?: "Подождите перед отправкой следующего сообщения."

    else -> ProblemMessages[p.code] ?: "Не удалось выполнить действие. Попробуйте ещё раз."
}

fun fieldText(field: String): String = when (field.substringBefore('.')) {
    "nickname" -> "Псевдоним должен содержать от 3 до 20 символов."

    "email" -> "Введите корректный адрес почты."

    "password",
    "new_password",
    -> "Пароль должен содержать от 8 до 128 символов."

    "code" -> "Введите 6 цифр из письма."

    "name" -> "Название должно содержать от 3 до 40 символов."

    "album_url",
    "url",
    -> "Нужна ссылка на альбом Яндекс Музыки."

    "file" -> "Выберите целое изображение JPEG или PNG до 5 МБ и 20 мегапикселей."

    "body" -> "Введите сообщение до 1000 символов."

    "topic_ids" -> "Проверьте количество выбранных тем."

    else -> "Проверьте значение этого поля."
}
