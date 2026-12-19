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
 * Repository of users' interactions with books.
 */
public interface InteractionRepository extends JpaRepository<Interaction, Long> {

    /**
     * The user's latest events, newest first.
     *
     * @param userId   user identifier
     * @param pageable result size limit
     * @return events
     */
    @Query("""
            select new ru.itmo.catalog.dto.HistoryEvent(i.book.id, i.type, i.createdAt)
            from Interaction i where i.userId = :userId order by i.createdAt desc""")
    List<HistoryEvent> recentHistory(@Param("userId") String userId, Pageable pageable);

    /**
     * Book identifiers in descending order of interaction count.
     *
     * @param pageable result size limit
     * @return identifiers of popular books
     */
    @Query("select i.book.id from Interaction i group by i.book.id order by count(i) desc, i.book.id")
    List<Long> popularBookIds(Pageable pageable);

    /**
     * Users who opened a recommended book after being shown their group's recommendations.
     *
     * @param source traffic source
     * @return number of users by group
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
     * Converted users by group: visits from the recommendation block.
     *
     * @return number of users by group
     */
    default List<VariantCount> convertedUsers() {
        return convertedUsers(InteractionSource.RECOMMENDATION);
    }

    /**
     * Deletes all interactions with a book.
     *
     * @param bookId book identifier
     */
    @Modifying
    @Query("delete from Interaction i where i.book.id = :bookId")
    void deleteByBookId(@Param("bookId") Long bookId);
}
