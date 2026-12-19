package ru.itmo.catalog.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.itmo.catalog.dto.AskResponse;
import ru.itmo.catalog.dto.ScoredBook;
import ru.itmo.catalog.ml.MlClient;

import java.util.List;

/**
 * Semantic search, similar books and the assistant: ML service results are matched with books from the DB.
 */
@Service
@RequiredArgsConstructor
public class DiscoveryService {

    private final MlClient ml;
    private final BookService books;

    /**
     * Searches for books by the meaning of the query.
     *
     * @param query query text
     * @param limit maximum number of results
     * @return books in descending order of relevance
     */
    public List<ScoredBook> semanticSearch(String query, int limit) {
        return books.scored(ml.search(query, limit));
    }

    /**
     * Finds books similar to the given one.
     *
     * @param bookId book identifier
     * @param limit  maximum number of results
     * @return similar books
     * @throws EntityNotFoundException if the book is not found
     */
    public List<ScoredBook> similar(Long bookId, int limit) {
        books.get(bookId);
        return books.scored(ml.similar(bookId, limit));
    }

    /**
     * Answers a question about the catalog based on the books found.
     *
     * @param question question
     * @return the answer and source books
     */
    public AskResponse ask(String question) {
        MlClient.Answer answer = ml.ask(question);
        List<MlClient.Hit> hits = answer.sources().stream()
                .map(source -> new MlClient.Hit(source.id(), source.score()))
                .toList();
        return new AskResponse(answer.answer(), answer.llmEnabled(), books.scored(hits));
    }
}
