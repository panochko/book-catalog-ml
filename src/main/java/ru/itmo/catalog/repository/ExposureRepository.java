package ru.itmo.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.itmo.catalog.domain.Exposure;
import ru.itmo.catalog.domain.Variant;
import ru.itmo.catalog.dto.VariantCount;

import java.util.List;

/**
 * Repository of experiment participants.
 */
public interface ExposureRepository extends JpaRepository<Exposure, Long> {

    /**
     * Checks whether the user is already counted in the group.
     *
     * @param userId  user identifier
     * @param variant group
     * @return {@code true} if a record exists
     */
    boolean existsByUserIdAndVariant(String userId, Variant variant);

    /**
     * Number of unique users who received recommendations, by group.
     *
     * @return number of users by group
     */
    @Query("""
            select new ru.itmo.catalog.dto.VariantCount(e.variant, count(distinct e.userId))
            from Exposure e group by e.variant""")
    List<VariantCount> exposedUsers();
}
