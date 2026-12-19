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
 * Request body for recording a user's interaction with a book.
 *
 * @param userId     external user identifier
 * @param bookId     book identifier
 * @param type       interaction type
 * @param source     source; defaults to {@code CATALOG}
 * @param variant    experiment group, required for the {@code RECOMMENDATION} source
 * @param occurredAt moment of the event; defaults to now, used for importing history
 */
public record InteractionRequest(
        @NotBlank @Size(max = 64) String userId,
        @NotNull Long bookId,
        @NotNull InteractionType type,
        InteractionSource source,
        Variant variant,
        @PastOrPresent Instant occurredAt) {

    /**
     * Checks that the experiment group is set for a visit from recommendations.
     *
     * @return {@code true} if the request is valid
     */
    @AssertTrue(message = "variant is required for the RECOMMENDATION source")
    public boolean isVariantSpecified() {
        return source != InteractionSource.RECOMMENDATION || variant != null;
    }
}
