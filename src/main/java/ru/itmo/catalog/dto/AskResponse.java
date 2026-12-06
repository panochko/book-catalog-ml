package ru.itmo.catalog.dto;

import java.util.List;

/**
 * Ответ ассистента.
 *
 * @param answer     текст ответа; {@code null}, если языковая модель не настроена
 * @param llmEnabled настроена ли языковая модель
 * @param sources    книги, на которых основан ответ
 */
public record AskResponse(String answer, boolean llmEnabled, List<ScoredBook> sources) {
}
