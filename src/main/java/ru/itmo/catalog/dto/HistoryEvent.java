package ru.itmo.catalog.dto;

import ru.itmo.catalog.domain.InteractionType;

import java.time.Instant;

/**
 * An event from the user's history: input for building the interest profile.
 *
 * @param bookId    book identifier
 * @param type      interaction type
 * @param createdAt moment of the event
 */
public record HistoryEvent(Long bookId, InteractionType type, Instant createdAt) {
}
