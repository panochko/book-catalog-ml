package ru.itmo.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * A book in the catalog.
 */
@Entity
@Table(name = "books", indexes = {
        @Index(name = "idx_books_author", columnList = "author"),
        @Index(name = "idx_books_genre", columnList = "genre")
})
@Getter
@Setter
@NoArgsConstructor
public class Book {

    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Title. */
    @Column(nullable = false)
    private String title;

    /** Author. */
    @Column(nullable = false)
    private String author;

    /** Unique ISBN. */
    @Column(unique = true, length = 20)
    private String isbn;

    /** Genre. */
    private String genre;

    /** Description; the semantic index is built from it. */
    @Column(length = 5000)
    private String description;

    /** Publication year. */
    private Integer publicationYear;

    /** Price. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    /** Quantity in stock. */
    @Column(nullable = false)
    private int stock;
}
