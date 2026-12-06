package ru.itmo.catalog.web;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import ru.itmo.catalog.ml.MlUnavailableException;

import java.util.stream.Collectors;

/**
 * Преобразует исключения в ответы формата RFC 9457 ({@link ProblemDetail}).
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /**
     * Книга не найдена.
     *
     * @param e исключение
     * @return ответ 404
     */
    @ExceptionHandler(EntityNotFoundException.class)
    public ProblemDetail notFound(EntityNotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /**
     * Нарушено ограничение БД, например уникальность ISBN.
     *
     * @param e исключение
     * @return ответ 409
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail conflict(DataIntegrityViolationException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Книга с таким ISBN уже существует");
    }

    /**
     * ML-сервис недоступен: поиск по смыслу, ассистент и индексация временно не работают, остальное API живо.
     *
     * @param e исключение
     * @return ответ 503
     */
    @ExceptionHandler(MlUnavailableException.class)
    public ProblemDetail mlUnavailable(MlUnavailableException e) {
        logger.warn(e.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "ML-сервис временно недоступен");
    }

    /**
     * Ошибки валидации тела запроса с перечнем невалидных полей.
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = ex.getBody();
        body.setProperty("errors", ex.getFieldErrors().stream().collect(Collectors.toMap(
                FieldError::getField, f -> String.valueOf(f.getDefaultMessage()), (a, b) -> a)));
        return handleExceptionInternal(ex, body, headers, status, request);
    }
}
