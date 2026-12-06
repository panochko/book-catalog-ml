package ru.itmo.catalog.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.itmo.catalog.dto.AskResponse;
import ru.itmo.catalog.dto.ScoredBook;
import ru.itmo.catalog.ml.MlClient;

import java.util.List;

/**
 * Поиск по смыслу, похожие книги и ассистент: результаты ML-сервиса сопоставляются с книгами из БД.
 */
@Service
@RequiredArgsConstructor
public class DiscoveryService {

    private final MlClient ml;
    private final BookService books;

    /**
     * Ищет книги по смыслу запроса.
     *
     * @param query текст запроса
     * @param limit максимум результатов
     * @return книги по убыванию релевантности
     */
    public List<ScoredBook> semanticSearch(String query, int limit) {
        return books.scored(ml.search(query, limit));
    }

    /**
     * Подбирает книги, похожие на заданную.
     *
     * @param bookId идентификатор книги
     * @param limit  максимум результатов
     * @return похожие книги
     * @throws EntityNotFoundException если книга не найдена
     */
    public List<ScoredBook> similar(Long bookId, int limit) {
        books.get(bookId);
        return books.scored(ml.similar(bookId, limit));
    }

    /**
     * Отвечает на вопрос о каталоге с опорой на найденные книги.
     *
     * @param question вопрос
     * @return ответ и книги-источники
     */
    public AskResponse ask(String question) {
        MlClient.Answer answer = ml.ask(question);
        List<MlClient.Hit> hits = answer.sources().stream()
                .map(source -> new MlClient.Hit(source.id(), source.score()))
                .toList();
        return new AskResponse(answer.answer(), answer.llmEnabled(), books.scored(hits));
    }
}
