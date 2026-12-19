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
 * Business logic of the book catalog.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository repository;
    private final InteractionRepository interactions;
    private final ApplicationEventPublisher events;

    /**
     * Returns a page of books matching the filter.
     *
     * @param filter   filter parameters
     * @param pageable pagination and sorting parameters
     * @return page of books
     */
    public Page<BookResponse> search(BookFilter filter, Pageable pageable) {
        return repository.findAll(filter.toSpecification(), pageable).map(BookResponse::from);
    }

    /**
     * Returns a book by its identifier.
     *
     * @param id identifier
     * @return the book
     * @throws EntityNotFoundException if the book is not found
     */
    public BookResponse get(Long id) {
        return BookResponse.from(find(id));
    }

    /**
     * Creates a book and sends it to the vector index after the transaction commits.
     *
     * @param request book data
     * @return the created book
     */
    @Transactional
    public BookResponse create(BookRequest request) {
        Book book = repository.save(request.applyTo(new Book()));
        events.publishEvent(new BookEvents.Upserted(MlClient.Doc.from(book)));
        return BookResponse.from(book);
    }

    /**
     * Fully updates a book and its vector index entry.
     *
     * @param id      identifier
     * @param request new data
     * @return the updated book
     * @throws EntityNotFoundException if the book is not found
     */
    @Transactional
    public BookResponse update(Long id, BookRequest request) {
        Book book = request.applyTo(find(id));
        events.publishEvent(new BookEvents.Upserted(MlClient.Doc.from(book)));
        return BookResponse.from(book);
    }

    /**
     * Deletes a book along with its interactions and vector index entry.
     *
     * @param id identifier
     * @throws EntityNotFoundException if the book is not found
     */
    @Transactional
    public void delete(Long id) {
        Book book = find(id);
        interactions.deleteByBookId(id);
        repository.delete(book);
        events.publishEvent(new BookEvents.Deleted(id));
    }

    /**
     * Matches ML service results with books from the DB, preserving order; deleted books are skipped.
     *
     * @param hits search or recommendation results
     * @return books with scores
     */
    public List<ScoredBook> scored(List<MlClient.Hit> hits) {
        Map<Long, Book> byId = byId(hits.stream().map(MlClient.Hit::id).toList());
        return hits.stream()
                .filter(hit -> byId.containsKey(hit.id()))
                .map(hit -> new ScoredBook(BookResponse.from(byId.get(hit.id())), hit.score()))
                .toList();
    }

    /**
     * Returns books by identifiers without scores, preserving order; nonexistent ones are skipped.
     *
     * @param ids book identifiers
     * @return the books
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
                .orElseThrow(() -> new EntityNotFoundException("Book with id=" + id + " not found"));
    }
}
