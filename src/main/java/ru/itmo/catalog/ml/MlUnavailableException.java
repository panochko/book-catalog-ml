package ru.itmo.catalog.ml;

/**
 * ML-сервис недоступен или вернул ошибку.
 */
public class MlUnavailableException extends RuntimeException {

    /**
     * Создаёт исключение.
     *
     * @param message описание сбоя
     * @param cause   исходная ошибка HTTP-клиента
     */
    public MlUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
