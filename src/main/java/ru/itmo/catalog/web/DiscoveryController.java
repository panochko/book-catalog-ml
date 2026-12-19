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
 * REST controller for ML features: semantic search, similar books, recommendations and the assistant.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class DiscoveryController {

    private final DiscoveryService discovery;
    private final RecommendationService recommendations;

    /**
     * Searches for books by the meaning of the query.
     *
     * @param q     query in natural language
     * @param limit maximum number of results
     * @return books in descending order of relevance
     */
    @GetMapping("/books/semantic-search")
    public List<ScoredBook> semanticSearch(@RequestParam @NotBlank @Size(max = 500) String q,
                                           @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return discovery.semanticSearch(q, limit);
    }

    /**
     * Returns books similar to the given one.
     *
     * @param id    book identifier
     * @param limit maximum number of results
     * @return similar books
     */
    @GetMapping("/books/{id}/similar")
    public List<ScoredBook> similar(@PathVariable Long id,
                                    @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return discovery.similar(id, limit);
    }

    /**
     * Returns recommendations for a user and records their participation in the experiment.
     *
     * @param userId user identifier
     * @param limit  how many books to return
     * @return recommendations
     */
    @GetMapping("/recommendations")
    public RecommendationResponse recommendations(@RequestParam @NotBlank @Size(max = 64) String userId,
                                                  @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return recommendations.recommend(userId, limit);
    }

    /**
     * Answers a question about the catalog.
     *
     * @param request question
     * @return the answer and source books
     */
    @PostMapping("/assistant/ask")
    public AskResponse ask(@Valid @RequestBody AskRequest request) {
        return discovery.ask(request.question());
    }
}
