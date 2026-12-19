package ru.itmo.catalog.dto;

/**
 * A book in search or recommendation results.
 *
 * @param book  book
 * @param score similarity to the query or profile (cosine, up to 1); {@code null} for non-personalized results
 */
public record ScoredBook(BookResponse book, Double score) {
}
