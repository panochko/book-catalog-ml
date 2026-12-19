package ru.itmo.catalog.dto;

import java.util.List;

/**
 * A/B experiment results: treatment group (personalized recommendations) versus control (popular books).
 * The metric comparison is {@code null} while either group has no users.
 *
 * @param variants     group metrics
 * @param absoluteLift conversion difference, TREATMENT − CONTROL
 * @param relativeLift relative conversion lift; {@code null} if the control conversion is zero
 * @param pValue       two-sided p-value of the two-proportion z-test
 * @param ciLow        lower bound of the 95% confidence interval of the conversion difference
 * @param ciHigh       upper bound of the 95% confidence interval of the conversion difference
 * @param significant  whether the difference is significant at the 5% level
 */
public record ExperimentReport(
        List<VariantStats> variants,
        Double absoluteLift,
        Double relativeLift,
        Double pValue,
        Double ciLow,
        Double ciHigh,
        boolean significant) {
}
