package ru.itmo.catalog.dto;

/**
 * Книга в выдаче поиска или рекомендаций.
 *
 * @param book  книга
 * @param score сходство с запросом или профилем (косинус, до 1); {@code null} для неперсональных выдач
 */
public record ScoredBook(BookResponse book, Double score) {
}
