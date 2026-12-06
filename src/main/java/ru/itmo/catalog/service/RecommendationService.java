package ru.itmo.catalog.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import ru.itmo.catalog.domain.Variant;
import ru.itmo.catalog.dto.HistoryEvent;
import ru.itmo.catalog.dto.RecommendationResponse;
import ru.itmo.catalog.dto.ScoredBook;
import ru.itmo.catalog.ml.MlClient;
import ru.itmo.catalog.ml.MlUnavailableException;
import ru.itmo.catalog.repository.InteractionRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Рекомендации с A/B-экспериментом: тестовая группа получает персональные рекомендации ML-сервиса,
 * контрольная и пользователи без истории — самые популярные книги.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendationService {

    private static final int HISTORY_LIMIT = 200;
    private static final double SECONDS_PER_DAY = 86_400.0;

    private final InteractionRepository interactions;
    private final ExperimentService experiments;
    private final BookService books;
    private final MlClient ml;

    /**
     * Подбирает книги пользователю. Если ML-сервис недоступен, тестовая группа получает популярные книги,
     * а показ всё равно засчитывается ей по принципу intention-to-treat.
     *
     * @param userId идентификатор пользователя
     * @param limit  сколько книг вернуть
     * @return рекомендации, группа эксперимента и признак персонализации
     */
    public RecommendationResponse recommend(String userId, int limit) {
        List<HistoryEvent> history = interactions.recentHistory(userId, PageRequest.ofSize(HISTORY_LIMIT));
        if (history.isEmpty()) {
            return new RecommendationResponse(null, false, popular(Set.of(), limit));
        }
        Variant variant = experiments.assign(userId);
        experiments.recordExposure(userId, variant);
        if (variant == Variant.TREATMENT) {
            try {
                List<ScoredBook> items = books.scored(ml.recommend(toItems(history), limit));
                if (!items.isEmpty()) {
                    return new RecommendationResponse(variant, true, items);
                }
            } catch (MlUnavailableException e) {
                log.warn("Рекомендации ML недоступны, показаны популярные книги: {}", e.getMessage());
            }
        }
        Set<Long> seen = history.stream().map(HistoryEvent::bookId).collect(Collectors.toSet());
        return new RecommendationResponse(variant, false, popular(seen, limit));
    }

    private List<ScoredBook> popular(Set<Long> seen, int limit) {
        List<Long> ids = interactions.popularBookIds(PageRequest.ofSize(limit + seen.size())).stream()
                .filter(id -> !seen.contains(id))
                .limit(limit)
                .toList();
        return books.unscored(ids);
    }

    private static List<MlClient.HistoryItem> toItems(List<HistoryEvent> history) {
        Instant now = Instant.now();
        return history.stream()
                .map(event -> new MlClient.HistoryItem(event.bookId(), event.type().name().toLowerCase(Locale.ROOT),
                        Math.max(0.0, Duration.between(event.createdAt(), now).toSeconds() / SECONDS_PER_DAY)))
                .toList();
    }
}
