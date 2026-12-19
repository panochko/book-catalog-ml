package ru.itmo.catalog.dto;

import java.util.List;

/**
 * The assistant's answer.
 *
 * @param answer     answer text; {@code null} if no language model is configured
 * @param llmEnabled whether a language model is configured
 * @param sources    books the answer is based on
 */
public record AskResponse(String answer, boolean llmEnabled, List<ScoredBook> sources) {
}
