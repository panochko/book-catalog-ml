package ru.itmo.catalog.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.catalog.dto.AskRequest;
import ru.itmo.catalog.dto.AskResponse;
import ru.itmo.catalog.dto.RecommendationResponse;
import ru.itmo.catalog.dto.ScoredBook;
import ru.itmo.catalog.service.DiscoveryService;
import ru.itmo.catalog.service.RecommendationService;

import java.util.List;

/**
 * REST-контроллер ML-функций: семантический поиск, похожие книги, рекомендации и ассистент.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class DiscoveryController {

    private final DiscoveryService discovery;
    private final RecommendationService recommendations;

    /**
     * Ищет книги по смыслу запроса.
     *
     * @param q     запрос на естественном языке
     * @param limit максимум результатов
     * @return книги по убыванию релевантности
     */
    @GetMapping("/books/semantic-search")
    public List<ScoredBook> semanticSearch(@RequestParam @NotBlank @Size(max = 500) String q,
                                           @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return discovery.semanticSearch(q, limit);
    }

    /**
     * Возвращает книги, похожие на заданную.
     *
     * @param id    идентификатор книги
     * @param limit максимум результатов
     * @return похожие книги
     */
    @GetMapping("/books/{id}/similar")
    public List<ScoredBook> similar(@PathVariable Long id,
                                    @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return discovery.similar(id, limit);
    }

    /**
     * Возвращает рекомендации для пользователя и фиксирует его участие в эксперименте.
     *
     * @param userId идентификатор пользователя
     * @param limit  сколько книг вернуть
     * @return рекомендации
     */
    @GetMapping("/recommendations")
    public RecommendationResponse recommendations(@RequestParam @NotBlank @Size(max = 64) String userId,
                                                  @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return recommendations.recommend(userId, limit);
    }

    /**
     * Отвечает на вопрос о каталоге.
     *
     * @param request вопрос
     * @return ответ и книги-источники
     */
    @PostMapping("/assistant/ask")
    public AskResponse ask(@Valid @RequestBody AskRequest request) {
        return discovery.ask(request.question());
    }
}
