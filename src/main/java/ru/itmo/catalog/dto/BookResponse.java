package ru.itmo.catalog.dto;

import ru.itmo.catalog.domain.Book;

import java.math.BigDecimal;

/**
 * Representation of a book in an API response.
 *
 * @param id              identifier
 * @param title           title
 * @param author          author
 * @param isbn            ISBN
 * @param genre           genre
 * @param description     description
 * @param publicationYear publication year
 * @param price           price
 * @param stock           quantity in stock
 */
public record BookResponse(
        Long id,
        String title,
        String author,
        String isbn,
        String genre,
        String description,
        Integer publicationYear,
        BigDecimal price,
        int stock) {

    /**
     * Builds a response from the entity.
     *
     * @param b book entity
     * @return DTO for the client
     */
    public static BookResponse from(Book b) {
        return new BookResponse(b.getId(), b.getTitle(), b.getAuthor(), b.getIsbn(), b.getGenre(),
                b.getDescription(), b.getPublicationYear(), b.getPrice(), b.getStock());
    }
}
