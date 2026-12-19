package ru.itmo.catalog.web;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.catalog.ml.BookIndexer;

import java.util.Map;

/**
 * Administrative operations. There is no protection: before exposing to a network, put {@code /api/admin} behind authorization.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final BookIndexer indexer;

    /**
     * Fully reindexes the catalog in the ML service.
     *
     * @return number of books sent
     */
    @PostMapping("/reindex")
    public Map<String, Integer> reindex() {
        return Map.of("indexed", indexer.reindexAll());
    }
}
