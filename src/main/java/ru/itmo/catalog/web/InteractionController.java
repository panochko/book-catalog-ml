package ru.itmo.catalog.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.catalog.dto.InteractionRequest;
import ru.itmo.catalog.dto.InteractionResponse;
import ru.itmo.catalog.service.InteractionService;

/**
 * REST controller for user events.
 */
@RestController
@RequestMapping("/api/interactions")
@RequiredArgsConstructor
public class InteractionController {

    private final InteractionService service;

    /**
     * Records a user's interaction with a book.
     *
     * @param request event data
     * @return record identifier
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InteractionResponse record(@Valid @RequestBody InteractionRequest request) {
        return service.record(request);
    }
}
