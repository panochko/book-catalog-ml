package ru.itmo.catalog.dto;

import ru.itmo.catalog.domain.Variant;

import java.util.List;

/**
 * Рекомендации для пользователя.
 *
 * @param variant      группа эксперимента; {@code null}, если пользователь без истории и в эксперименте не участвует
 * @param personalized {@code true}, если список построен ML-сервисом, а не взят из популярных
 * @param items        рекомендованные книги в порядке показа
 */
public record RecommendationResponse(Variant variant, boolean personalized, List<ScoredBook> items) {
}
