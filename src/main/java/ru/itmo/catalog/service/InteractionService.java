package ru.itmo.catalog.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.catalog.domain.Book;
import ru.itmo.catalog.domain.Interaction;
import ru.itmo.catalog.domain.InteractionSource;
import ru.itmo.catalog.dto.InteractionRequest;
import ru.itmo.catalog.dto.InteractionResponse;
import ru.itmo.catalog.repository.BookRepository;
import ru.itmo.catalog.repository.InteractionRepository;

import java.time.Instant;

/**
 * Запись взаимодействий пользователей с книгами.
 */
@Service
@RequiredArgsConstructor
public class InteractionService {

    private final InteractionRepository interactions;
    private final BookRepository books;

    /**
     * Сохраняет взаимодействие.
     *
     * @param request данные события
     * @return идентификатор записи
     * @throws EntityNotFoundException если книга не найдена
     */
    @Transactional
    public InteractionResponse record(InteractionRequest request) {
        Book book = books.findById(request.bookId()).orElseThrow(
                () -> new EntityNotFoundException("Книга с id=" + request.bookId() + " не найдена"));
        Interaction saved = interactions.save(Interaction.builder()
                .userId(request.userId())
                .book(book)
                .type(request.type())
                .source(request.source() == null ? InteractionSource.CATALOG : request.source())
                .variant(request.variant())
                .createdAt(request.occurredAt() == null ? Instant.now() : request.occurredAt())
                .build());
        return new InteractionResponse(saved.getId());
    }
}
