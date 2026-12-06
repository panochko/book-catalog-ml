package ru.itmo.catalog.web;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.catalog.ml.BookIndexer;

import java.util.Map;

/**
 * Служебные операции. Защиты нет: перед публикацией в сеть закрой {@code /api/admin} авторизацией.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final BookIndexer indexer;

    /**
     * Полностью переиндексирует каталог в ML-сервисе.
     *
     * @return число отправленных книг
     */
    @PostMapping("/reindex")
    public Map<String, Integer> reindex() {
        return Map.of("indexed", indexer.reindexAll());
    }
}
