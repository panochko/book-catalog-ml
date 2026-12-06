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
 * Взаимодействие пользователя с книгой: источник данных для рекомендаций и метрик эксперимента.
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

    /** Идентификатор. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Внешний идентификатор пользователя. */
    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    /** Книга. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id")
    private Book book;

    /** Тип взаимодействия. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private InteractionType type;

    /** Источник перехода. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private InteractionSource source;

    /** Группа эксперимента, в рамках которой показана рекомендация; для обычных событий пусто. */
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private Variant variant;

    /** Момент события. */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
