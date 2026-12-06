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
 * HTTP-клиент ML-сервиса: индексация книг, семантический поиск, рекомендации и вопросы ассистенту.
 * Любой сбой связи или ответ с ошибкой превращается в {@link MlUnavailableException}.
 */
@Component
public class MlClient {

    private final RestClient http;

    /**
     * Создаёт клиент.
     *
     * @param baseUrl        адрес ML-сервиса
     * @param connectTimeout таймаут соединения
     * @param readTimeout    таймаут ответа; должен покрывать вызов языковой модели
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
     * Найденная книга.
     *
     * @param id    идентификатор книги
     * @param score сходство с запросом или профилем
     */
    public record Hit(long id, double score) {
    }

    /**
     * Книга для индексации.
     *
     * @param id          идентификатор
     * @param title       название
     * @param author      автор
     * @param genre       жанр
     * @param description описание
     * @param year        год издания
     */
    public record Doc(long id, String title, String author, String genre, String description, Integer year) {

        /**
         * Делает снимок сущности, безопасный для передачи в другой поток.
         *
         * @param b книга
         * @return документ для индекса
         */
        public static Doc from(Book b) {
            return new Doc(b.getId(), b.getTitle(), b.getAuthor(), b.getGenre(), b.getDescription(),
                    b.getPublicationYear());
        }
    }

    /**
     * Событие из истории пользователя.
     *
     * @param bookId идентификатор книги
     * @param event  тип события: view, like или purchase
     * @param ageDays давность события в днях
     */
    public record HistoryItem(@JsonProperty("book_id") long bookId, String event,
                              @JsonProperty("age_days") double ageDays) {
    }

    /**
     * Книга, использованная ассистентом как источник.
     *
     * @param id     идентификатор
     * @param score  релевантность
     * @param title  название
     * @param author автор
     */
    public record Source(long id, double score, String title, String author) {
    }

    /**
     * Ответ ассистента.
     *
     * @param answer     текст; {@code null}, если языковая модель не настроена
     * @param llmEnabled настроена ли языковая модель
     * @param sources    использованные книги
     */
    public record Answer(String answer, @JsonProperty("llm_enabled") boolean llmEnabled, List<Source> sources) {
    }

    private record Hits(List<Hit> hits) {
    }

    /**
     * Семантический поиск по смыслу запроса.
     *
     * @param query текст запроса
     * @param limit максимум результатов
     * @return книги по убыванию релевантности
     */
    public List<Hit> search(String query, int limit) {
        return call(() -> http.post().uri("/search").body(Map.of("query", query, "limit", limit))
                .retrieve().body(Hits.class)).hits();
    }

    /**
     * Книги, похожие на заданную.
     *
     * @param bookId идентификатор книги
     * @param limit  максимум результатов
     * @return похожие книги; пусто, если книга ещё не попала в индекс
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
     * Персональные рекомендации по истории пользователя.
     *
     * @param history события пользователя
     * @param limit   максимум результатов
     * @return книги в порядке показа; пусто, если по истории нельзя построить профиль
     */
    public List<Hit> recommend(List<HistoryItem> history, int limit) {
        return call(() -> http.post().uri("/recommend").body(Map.of("history", history, "limit", limit))
                .retrieve().body(Hits.class)).hits();
    }

    /**
     * Вопрос ассистенту: поиск книг и ответ языковой модели по ним.
     *
     * @param question вопрос
     * @return ответ с источниками
     */
    public Answer ask(String question) {
        return call(() -> http.post().uri("/ask").body(Map.of("question", question))
                .retrieve().body(Answer.class));
    }

    /**
     * Добавляет или обновляет книги в индексе.
     *
     * @param docs книги, не больше 1000 за вызов
     */
    public void upsert(List<Doc> docs) {
        call(() -> http.put().uri("/books").body(Map.of("books", docs)).retrieve().toBodilessEntity());
    }

    /**
     * Удаляет книгу из индекса.
     *
     * @param id идентификатор книги
     */
    public void delete(long id) {
        call(() -> http.delete().uri("/books/{id}", id).retrieve().toBodilessEntity());
    }

    private <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientException e) {
            throw new MlUnavailableException("ML-сервис недоступен: " + e.getMessage(), e);
        }
    }
}
