package ru.itmo.catalog.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.itmo.catalog.domain.Interaction;
import ru.itmo.catalog.domain.InteractionSource;
import ru.itmo.catalog.dto.HistoryEvent;
import ru.itmo.catalog.dto.VariantCount;

import java.util.List;

/**
 * Репозиторий взаимодействий пользователей с книгами.
 */
public interface InteractionRepository extends JpaRepository<Interaction, Long> {

    /**
     * Последние события пользователя, новые первыми.
     *
     * @param userId   идентификатор пользователя
     * @param pageable ограничение размера выборки
     * @return события
     */
    @Query("""
            select new ru.itmo.catalog.dto.HistoryEvent(i.book.id, i.type, i.createdAt)
            from Interaction i where i.userId = :userId order by i.createdAt desc""")
    List<HistoryEvent> recentHistory(@Param("userId") String userId, Pageable pageable);

    /**
     * Идентификаторы книг по убыванию числа взаимодействий.
     *
     * @param pageable ограничение размера выборки
     * @return идентификаторы популярных книг
     */
    @Query("select i.book.id from Interaction i group by i.book.id order by count(i) desc, i.book.id")
    List<Long> popularBookIds(Pageable pageable);

    /**
     * Пользователи, перешедшие в рекомендованную книгу после показа рекомендаций своей группы.
     *
     * @param source источник перехода
     * @return число пользователей по группам
     */
    @Query("""
            select new ru.itmo.catalog.dto.VariantCount(i.variant, count(distinct i.userId))
            from Interaction i
            where i.source = :source and i.variant is not null
              and exists (select 1 from Exposure e
                          where e.userId = i.userId and e.variant = i.variant and e.createdAt <= i.createdAt)
            group by i.variant""")
    List<VariantCount> convertedUsers(@Param("source") InteractionSource source);

    /**
     * Конвертировавшиеся пользователи по группам: переходы из блока рекомендаций.
     *
     * @return число пользователей по группам
     */
    default List<VariantCount> convertedUsers() {
        return convertedUsers(InteractionSource.RECOMMENDATION);
    }

    /**
     * Удаляет все взаимодействия с книгой.
     *
     * @param bookId идентификатор книги
     */
    @Modifying
    @Query("delete from Interaction i where i.book.id = :bookId")
    void deleteByBookId(@Param("bookId") Long bookId);
}
