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
 * Recording users' interactions with books.
 */
@Service
@RequiredArgsConstructor
public class InteractionService {

    private final InteractionRepository interactions;
    private final BookRepository books;

    /**
     * Saves an interaction.
     *
     * @param request event data
     * @return record identifier
     * @throws EntityNotFoundException if the book is not found
     */
    @Transactional
    public InteractionResponse record(InteractionRequest request) {
        Book book = books.findById(request.bookId()).orElseThrow(
                () -> new EntityNotFoundException("Book with id=" + request.bookId() + " not found"));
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
