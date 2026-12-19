package ru.itmo.catalog.ml;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import ru.itmo.catalog.domain.Book;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * HTTP client of the ML service: book indexing, semantic search, recommendations and assistant questions.
 * Any connection failure or error response is turned into a {@link MlUnavailableException}.
 */
@Component
public class MlClient {

    private final RestClient http;

    /**
     * Creates the client.
     *
     * @param baseUrl        ML service address
     * @param connectTimeout connection timeout
     * @param readTimeout    response timeout; must cover a language model call
     */
    public MlClient(@Value("${ml.base-url}") String baseUrl,
                    @Value("${ml.connect-timeout:2s}") Duration connectTimeout,
                    @Value("${ml.read-timeout:60s}") Duration readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    /**
     * A found book.
     *
     * @param id    book identifier
     * @param score similarity to the query or profile
     */
    public record Hit(long id, double score) {
    }

    /**
     * A book to be indexed.
     *
     * @param id          identifier
     * @param title       title
     * @param author      author
     * @param genre       genre
     * @param description description
     * @param year        publication year
     */
    public record Doc(long id, String title, String author, String genre, String description, Integer year) {

        /**
         * Takes a snapshot of the entity that is safe to pass to another thread.
         *
         * @param b book
         * @return document for the index
         */
        public static Doc from(Book b) {
            return new Doc(b.getId(), b.getTitle(), b.getAuthor(), b.getGenre(), b.getDescription(),
                    b.getPublicationYear());
        }
    }

    /**
     * An event from the user's history.
     *
     * @param bookId book identifier
     * @param event  event type: view, like or purchase
     * @param ageDays age of the event in days
     */
    public record HistoryItem(@JsonProperty("book_id") long bookId, String event,
                              @JsonProperty("age_days") double ageDays) {
    }

    /**
     * A book used by the assistant as a source.
     *
     * @param id     identifier
     * @param score  relevance
     * @param title  title
     * @param author author
     */
    public record Source(long id, double score, String title, String author) {
    }

    /**
     * The assistant's answer.
     *
     * @param answer     text; {@code null} if no language model is configured
     * @param llmEnabled whether a language model is configured
     * @param sources    books used
     */
    public record Answer(String answer, @JsonProperty("llm_enabled") boolean llmEnabled, List<Source> sources) {
    }

    private record Hits(List<Hit> hits) {
    }

    /**
     * Semantic search by the meaning of the query.
     *
     * @param query query text
     * @param limit maximum number of results
     * @return books in descending order of relevance
     */
    public List<Hit> search(String query, int limit) {
        return call(() -> http.post().uri("/search").body(Map.of("query", query, "limit", limit))
                .retrieve().body(Hits.class)).hits();
    }

    /**
     * Books similar to the given one.
     *
     * @param bookId book identifier
     * @param limit  maximum number of results
     * @return similar books; empty if the book is not in the index yet
     */
    public List<Hit> similar(long bookId, int limit) {
        return call(() -> {
            try {
                return http.get().uri("/books/{id}/similar?limit={limit}", bookId, limit)
                        .retrieve().body(Hits.class);
            } catch (HttpClientErrorException.NotFound e) {
                return new Hits(List.of());
            }
        }).hits();
    }

    /**
     * Personalized recommendations based on the user's history.
     *
     * @param history user events
     * @param limit   maximum number of results
     * @return books in display order; empty if no profile can be built from the history
     */
    public List<Hit> recommend(List<HistoryItem> history, int limit) {
        return call(() -> http.post().uri("/recommend").body(Map.of("history", history, "limit", limit))
                .retrieve().body(Hits.class)).hits();
    }

    /**
     * A question to the assistant: book search followed by a language model answer based on the results.
     *
     * @param question question
     * @return answer with sources
     */
    public Answer ask(String question) {
        return call(() -> http.post().uri("/ask").body(Map.of("question", question))
                .retrieve().body(Answer.class));
    }

    /**
     * Adds or updates books in the index.
     *
     * @param docs books, no more than 1000 per call
     */
    public void upsert(List<Doc> docs) {
        call(() -> http.put().uri("/books").body(Map.of("books", docs)).retrieve().toBodilessEntity());
    }

    /**
     * Removes a book from the index.
     *
     * @param id book identifier
     */
    public void delete(long id) {
        call(() -> http.delete().uri("/books/{id}", id).retrieve().toBodilessEntity());
    }

    private <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientException e) {
            throw new MlUnavailableException("ML service is unavailable: " + e.getMessage(), e);
        }
    }
}
