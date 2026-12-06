package ru.itmo.catalog.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import ru.itmo.catalog.domain.InteractionSource;
import ru.itmo.catalog.domain.InteractionType;
import ru.itmo.catalog.domain.Variant;

import java.time.Instant;

/**
 * Тело запроса на запись взаимодействия пользователя с книгой.
 *
 * @param userId     внешний идентификатор пользователя
 * @param bookId     идентификатор книги
 * @param type       тип взаимодействия
 * @param source     источник; по умолчанию {@code CATALOG}
 * @param variant    группа эксперимента, обязательна для источника {@code RECOMMENDATION}
 * @param occurredAt момент события; по умолчанию текущий, нужен для импорта истории
 */
public record InteractionRequest(
        @NotBlank @Size(max = 64) String userId,
        @NotNull Long bookId,
        @NotNull InteractionType type,
        InteractionSource source,
        Variant variant,
        @PastOrPresent Instant occurredAt) {

    /**
     * Проверяет, что для перехода из рекомендаций указана группа эксперимента.
     *
     * @return {@code true}, если запрос корректен
     */
    @AssertTrue(message = "Для источника RECOMMENDATION нужно указать variant")
    public boolean isVariantSpecified() {
        return source != InteractionSource.RECOMMENDATION || variant != null;
    }
}
