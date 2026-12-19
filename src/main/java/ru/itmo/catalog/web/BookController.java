package ru.itmo.catalog.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.catalog.dto.BookFilter;
import ru.itmo.catalog.dto.BookRequest;
import ru.itmo.catalog.dto.BookResponse;
import ru.itmo.catalog.service.BookService;

/**
 * REST controller of the book catalog.
 */
@RestController
@RequestMapping("/api/books")
@RequiredArgsConstructor
public class BookController {

    private final BookService service;

    /**
     * Returns books with filtering, pagination and sorting.
     *
     * @param filter   filter parameters from the query string
     * @param pageable {@code page}, {@code size}, {@code sort} parameters
     * @return page of books
     */
    @GetMapping
    public Page<BookResponse> search(BookFilter filter, @PageableDefault(sort = "id") Pageable pageable) {
        return service.search(filter, pageable);
    }

    /**
     * Returns a book by its identifier.
     *
     * @param id identifier
     * @return the book
     */
    @GetMapping("/{id}")
    public BookResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    /**
     * Creates a book.
     *
     * @param request book data
     * @return the created book
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse create(@Valid @RequestBody BookRequest request) {
        return service.create(request);
    }

    /**
     * Fully updates a book.
     *
     * @param id      identifier
     * @param request new data
     * @return the updated book
     */
    @PutMapping("/{id}")
    public BookResponse update(@PathVariable Long id, @Valid @RequestBody BookRequest request) {
        return service.update(id, request);
    }

    /**
     * Deletes a book.
     *
     * @param id identifier
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
