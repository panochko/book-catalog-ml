package ru.itmo.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * A question to the librarian assistant.
 *
 * @param question question in natural language
 */
public record AskRequest(@NotBlank @Size(max = 500) String question) {
}
