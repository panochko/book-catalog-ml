package ru.itmo.catalog.ml;

/**
 * The ML service is unavailable or returned an error.
 */
public class MlUnavailableException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param message failure description
     * @param cause   original HTTP client error
     */
    public MlUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
