package ru.itmo.catalog.domain;

/**
 * Where the user came to the book from.
 */
public enum InteractionSource {

    /** Regular catalog navigation. */
    CATALOG,

    /** Recommendation block; such events count as conversions in the A/B experiment. */
    RECOMMENDATION
}
