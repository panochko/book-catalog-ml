package ru.itmo.catalog.domain;

/**
 * Type of a user's interaction with a book; the stronger the signal, the greater its weight in the interest profile.
 */
public enum InteractionType {

    /** Viewing or opening the book page. */
    VIEW,

    /** The user liked the book. */
    LIKE,

    /** The user bought the book. */
    PURCHASE
}
