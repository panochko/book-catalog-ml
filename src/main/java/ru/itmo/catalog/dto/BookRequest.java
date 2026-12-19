package ru.itmo.catalog.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import ru.itmo.catalog.domain.Book;

import java.math.BigDecimal;

/**
 * Request body for creating or fully updating a book.
 *
 * @param title           title
 * @param author          author
 * @param isbn            ISBN, unique
 * @param genre           genre
 * @param description     description, used by semantic search and recommendations
 * @param publicationYear publication year
 * @param price           price
 * @param stock           quantity in stock
 */
public record BookRequest(
        @NotBlank String title,
        @NotBlank String author,
        @Size(max = 20) String isbn,
        String genre,
        @Size(max = 5000) String description,
        @Min(0) Integer publicationYear,
        @NotNull @PositiveOrZero BigDecimal price,
        @PositiveOrZero int stock) {

    /**
     * Copies the request values into the entity.
     *
     * @param book target entity
     * @return the same entity
     */
    public Book applyTo(Book book) {
        book.setTitle(title);
        book.setAuthor(author);
        book.setIsbn(isbn);
        book.setGenre(genre);
        book.setDescription(description);
        book.setPublicationYear(publicationYear);
        book.setPrice(price);
        book.setStock(stock);
        return book;
    }
}
