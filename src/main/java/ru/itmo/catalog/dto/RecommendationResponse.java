package ru.itmo.catalog.dto;

import ru.itmo.catalog.domain.Variant;

import java.util.List;

/**
 * Recommendations for a user.
 *
 * @param variant      experiment group; {@code null} if the user has no history and is not part of the experiment
 * @param personalized {@code true} if the list was built by the ML service rather than taken from popular books
 * @param items        recommended books in display order
 */
public record RecommendationResponse(Variant variant, boolean personalized, List<ScoredBook> items) {
}
