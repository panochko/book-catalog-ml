package ru.itmo.catalog.ml;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.itmo.catalog.domain.Book;
import ru.itmo.catalog.repository.BookRepository;

import java.util.List;

/**
 * Keeps the ML service's vector index in sync with the catalog.
 * Changes are sent asynchronously after the transaction commits; an indexing failure does not block the DB write,
 * and any drift is fixed by a full reindex.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BookIndexer {

    private static final int BATCH_SIZE = 200;

    private final MlClient ml;
    private final BookRepository books;

    @Value("${ml.reindex-on-startup:false}")
    private boolean reindexOnStartup;

    /**
     * Indexes a created or changed book.
     *
     * @param event event with a book snapshot
     */
    @Async
    @TransactionalEventListener
    public void onUpserted(BookEvents.Upserted event) {
        run("indexing book " + event.doc().id(), () -> ml.upsert(List.of(event.doc())));
    }

    /**
     * Removes a book from the index.
     *
     * @param event deletion event
     */
    @Async
    @TransactionalEventListener
    public void onDeleted(BookEvents.Deleted event) {
        run("removing book " + event.id(), () -> ml.delete(event.id()));
    }

    /**
     * Fully reindexes the catalog on startup if {@code ml.reindex-on-startup} is enabled.
     */
    @Async
    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (reindexOnStartup) {
            run("initial indexing", this::reindexAll);
        }
    }

    /**
     * Sends the whole catalog to the index in batches.
     *
     * @return number of books sent
     * @throws MlUnavailableException if the ML service is unavailable
     */
    public int reindexAll() {
        int total = 0;
        Page<Book> page;
        Pageable pageable = PageRequest.of(0, BATCH_SIZE, Sort.by("id"));
        do {
            page = books.findAll(pageable);
            if (page.hasContent()) {
                ml.upsert(page.getContent().stream().map(MlClient.Doc::from).toList());
            }
            total += page.getNumberOfElements();
            pageable = page.nextPageable();
        } while (page.hasNext());
        log.info("Books sent to the ML index: {}", total);
        return total;
    }

    private void run(String action, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException e) {
            log.warn("ML index: {} failed: {}", action, e.getMessage());
        }
    }
}
