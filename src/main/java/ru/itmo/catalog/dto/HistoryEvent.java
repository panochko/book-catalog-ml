package ru.itmo.catalog.dto;

import ru.itmo.catalog.domain.InteractionType;

import java.time.Instant;

/**
 * Событие из истории пользователя: вход для построения профиля интересов.
 *
 * @param bookId    идентификатор книги
 * @param type      тип взаимодействия
 * @param createdAt момент события
 */
public record HistoryEvent(Long bookId, InteractionType type, Instant createdAt) {
}
