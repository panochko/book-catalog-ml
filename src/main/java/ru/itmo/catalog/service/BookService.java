package ru.itmo.catalog.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.catalog.domain.Book;
import ru.itmo.catalog.dto.BookFilter;
import ru.itmo.catalog.dto.BookRequest;
import ru.itmo.catalog.dto.BookResponse;
import ru.itmo.catalog.dto.ScoredBook;
import ru.itmo.catalog.ml.BookEvents;
import ru.itmo.catalog.ml.MlClient;
import ru.itmo.catalog.repository.BookRepository;
import ru.itmo.catalog.repository.InteractionRepository;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Бизнес-логика каталога книг.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository repository;
    private final InteractionRepository interactions;
    private final ApplicationEventPublisher events;

    /**
     * Возвращает страницу книг, подходящих под фильтр.
     *
     * @param filter   параметры фильтрации
     * @param pageable параметры пагинации и сортировки
     * @return страница книг
     */
    public Page<BookResponse> search(BookFilter filter, Pageable pageable) {
        return repository.findAll(filter.toSpecification(), pageable).map(BookResponse::from);
    }

    /**
     * Возвращает книгу по идентификатору.
     *
     * @param id идентификатор
     * @return книга
     * @throws EntityNotFoundException если книга не найдена
     */
    public BookResponse get(Long id) {
        return BookResponse.from(find(id));
    }

    /**
     * Создаёт книгу и после фиксации транзакции отправляет её в векторный индекс.
     *
     * @param request данные книги
     * @return созданная книга
     */
    @Transactional
    public BookResponse create(BookRequest request) {
        Book book = repository.save(request.applyTo(new Book()));
        events.publishEvent(new BookEvents.Upserted(MlClient.Doc.from(book)));
        return BookResponse.from(book);
    }

    /**
     * Полностью обновляет книгу и её запись в векторном индексе.
     *
     * @param id      идентификатор
     * @param request новые данные
     * @return обновлённая книга
     * @throws EntityNotFoundException если книга не найдена
     */
    @Transactional
    public BookResponse update(Long id, BookRequest request) {
        Book book = request.applyTo(find(id));
        events.publishEvent(new BookEvents.Upserted(MlClient.Doc.from(book)));
        return BookResponse.from(book);
    }

    /**
     * Удаляет книгу вместе с её взаимодействиями и записью в векторном индексе.
     *
     * @param id идентификатор
     * @throws EntityNotFoundException если книга не найдена
     */
    @Transactional
    public void delete(Long id) {
        Book book = find(id);
        interactions.deleteByBookId(id);
        repository.delete(book);
        events.publishEvent(new BookEvents.Deleted(id));
    }

    /**
     * Сопоставляет результаты ML-сервиса с книгами из БД, сохраняя порядок; удалённые книги пропускаются.
     *
     * @param hits результаты поиска или рекомендаций
     * @return книги с оценками
     */
    public List<ScoredBook> scored(List<MlClient.Hit> hits) {
        Map<Long, Book> byId = byId(hits.stream().map(MlClient.Hit::id).toList());
        return hits.stream()
                .filter(hit -> byId.containsKey(hit.id()))
                .map(hit -> new ScoredBook(BookResponse.from(byId.get(hit.id())), hit.score()))
                .toList();
    }

    /**
     * Возвращает книги по идентификаторам без оценок, сохраняя порядок; несуществующие пропускаются.
     *
     * @param ids идентификаторы книг
     * @return книги
     */
    public List<ScoredBook> unscored(List<Long> ids) {
        Map<Long, Book> byId = byId(ids);
        return ids.stream()
                .filter(byId::containsKey)
                .map(id -> new ScoredBook(BookResponse.from(byId.get(id)), null))
                .toList();
    }

    private Map<Long, Book> byId(List<Long> ids) {
        return repository.findAllById(ids).stream().collect(Collectors.toMap(Book::getId, Function.identity()));
    }

    private Book find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Книга с id=" + id + " не найдена"));
    }
}
