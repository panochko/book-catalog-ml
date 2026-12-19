package ru.itmo.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * A user's interaction with a book: the data source for recommendations and experiment metrics.
 */
@Entity
@Table(name = "interactions", indexes = {
        @Index(name = "idx_interactions_user", columnList = "user_id, created_at"),
        @Index(name = "idx_interactions_book", columnList = "book_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Interaction {

    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** External user identifier. */
    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    /** Book. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id")
    private Book book;

    /** Interaction type. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private InteractionType type;

    /** Traffic source. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private InteractionSource source;

    /** Experiment group in which the recommendation was shown; empty for regular events. */
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private Variant variant;

    /** Moment of the event. */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
