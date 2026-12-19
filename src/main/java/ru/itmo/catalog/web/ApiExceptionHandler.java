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
 * Converts exceptions into RFC 9457 responses ({@link ProblemDetail}).
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /**
     * Book not found.
     *
     * @param e exception
     * @return 404 response
     */
    @ExceptionHandler(EntityNotFoundException.class)
    public ProblemDetail notFound(EntityNotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /**
     * A database constraint was violated, for example ISBN uniqueness.
     *
     * @param e exception
     * @return 409 response
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail conflict(DataIntegrityViolationException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "A book with this ISBN already exists");
    }

    /**
     * The ML service is unavailable: semantic search, the assistant and indexing are temporarily down, the rest of the API works.
     *
     * @param e exception
     * @return 503 response
     */
    @ExceptionHandler(MlUnavailableException.class)
    public ProblemDetail mlUnavailable(MlUnavailableException e) {
        logger.warn(e.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "ML service is temporarily unavailable");
    }

    /**
     * Request body validation errors with a list of invalid fields.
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
