package ru.itmo.catalog.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Пишет по одной JSON-строке на запрос для монитора безопасности.
 * JSON-сериализация экранирует переводы строк, поэтому подделать запись журнала через URL нельзя.
 * Тела запросов и заголовки авторизации не логируются.
 */
@Component
@RequiredArgsConstructor
public class AccessLogFilter extends OncePerRequestFilter {

    private static final Logger ACCESS = LoggerFactory.getLogger("ACCESS");

    private final ObjectMapper mapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long started = System.nanoTime();
        boolean completed = false;
        try {
            chain.doFilter(request, response);
            completed = true;
        } finally {
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("ts", Instant.now().toString());
            event.put("ip", request.getRemoteAddr());
            event.put("method", request.getMethod());
            event.put("path", cut(request.getRequestURI()));
            event.put("query", cut(request.getQueryString()));
            event.put("status", completed ? response.getStatus() : 500);
            event.put("duration_ms", (System.nanoTime() - started) / 1_000_000);
            event.put("user_agent", cut(request.getHeader("User-Agent")));
            ACCESS.info(mapper.writeValueAsString(event));
        }
    }

    private static String cut(String value) {
        if (value == null) {
            return "";
        }
        return value.length() <= 1000 ? value : value.substring(0, 1000);
    }
}
