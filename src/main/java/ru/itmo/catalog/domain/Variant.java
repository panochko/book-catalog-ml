package ru.itmo.catalog.domain;

/**
 * Group of the recommendation A/B experiment.
 */
public enum Variant {

    /** Control group: the most popular books. */
    CONTROL,

    /** Treatment group: personalized recommendations from the ML service. */
    TREATMENT
}
