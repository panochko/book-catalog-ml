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
 * Держит векторный индекс ML-сервиса в соответствии с каталогом.
 * Изменения отправляются асинхронно после фиксации транзакции; сбой индексации не мешает записи в БД,
 * а расхождение устраняется полной переиндексацией.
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
     * Индексирует созданную или изменённую книгу.
     *
     * @param event событие со снимком книги
     */
    @Async
    @TransactionalEventListener
    public void onUpserted(BookEvents.Upserted event) {
        run("индексация книги " + event.doc().id(), () -> ml.upsert(List.of(event.doc())));
    }

    /**
     * Удаляет книгу из индекса.
     *
     * @param event событие удаления
     */
    @Async
    @TransactionalEventListener
    public void onDeleted(BookEvents.Deleted event) {
        run("удаление книги " + event.id(), () -> ml.delete(event.id()));
    }

    /**
     * Полностью переиндексирует каталог при старте, если включено {@code ml.reindex-on-startup}.
     */
    @Async
    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (reindexOnStartup) {
            run("начальная индексация", this::reindexAll);
        }
    }

    /**
     * Отправляет весь каталог в индекс пакетами.
     *
     * @return число отправленных книг
     * @throws MlUnavailableException если ML-сервис недоступен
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
        log.info("В ML-индекс отправлено книг: {}", total);
        return total;
    }

    private void run(String action, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException e) {
            log.warn("ML-индекс: {} не выполнена: {}", action, e.getMessage());
        }
    }
}
