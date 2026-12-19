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
 * A user's participation in the experiment: the moment they first received their group's recommendations.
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

    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** External user identifier. */
    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    /** Group the user was assigned to. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Variant variant;

    /** Moment of the first exposure. */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
