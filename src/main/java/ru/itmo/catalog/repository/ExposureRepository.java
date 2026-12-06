package ru.itmo.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.itmo.catalog.domain.Exposure;
import ru.itmo.catalog.domain.Variant;
import ru.itmo.catalog.dto.VariantCount;

import java.util.List;

/**
 * Репозиторий участников эксперимента.
 */
public interface ExposureRepository extends JpaRepository<Exposure, Long> {

    /**
     * Проверяет, что пользователь уже учтён в группе.
     *
     * @param userId  идентификатор пользователя
     * @param variant группа
     * @return {@code true}, если запись есть
     */
    boolean existsByUserIdAndVariant(String userId, Variant variant);

    /**
     * Число уникальных пользователей, получивших рекомендации, по группам.
     *
     * @return число пользователей по группам
     */
    @Query("""
            select new ru.itmo.catalog.dto.VariantCount(e.variant, count(distinct e.userId))
            from Exposure e group by e.variant""")
    List<VariantCount> exposedUsers();
}
