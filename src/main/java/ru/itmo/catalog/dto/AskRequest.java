package ru.itmo.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Вопрос ассистенту библиотекаря.
 *
 * @param question вопрос на естественном языке
 */
public record AskRequest(@NotBlank @Size(max = 500) String question) {
}
