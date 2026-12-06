package ru.itmo.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Участие пользователя в эксперименте: момент, когда он впервые получил рекомендации своей группы.
 */
@Entity
@Table(name = "exposures", uniqueConstraints = @UniqueConstraint(
        name = "uk_exposures_user_variant", columnNames = {"user_id", "variant"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Exposure {

    /** Идентификатор. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Внешний идентификатор пользователя. */
    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    /** Группа, в которую попал пользователь. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Variant variant;

    /** Момент первого показа. */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
