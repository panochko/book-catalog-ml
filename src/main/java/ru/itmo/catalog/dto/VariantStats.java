package ru.itmo.catalog.dto;

import ru.itmo.catalog.domain.Variant;

/**
 * Metrics of one experiment group.
 *
 * @param variant         group
 * @param exposedUsers    users who were shown recommendations
 * @param convertedUsers  users who opened at least one recommended book after exposure
 * @param conversionRate  share of converted users
 */
public record VariantStats(Variant variant, long exposedUsers, long convertedUsers, double conversionRate) {

    /**
     * Computes a group's conversion.
     *
     * @param variant   group
     * @param exposed   number of exposed users
     * @param converted number of users who clicked through
     * @return group metrics
     */
    public static VariantStats of(Variant variant, long exposed, long converted) {
        return new VariantStats(variant, exposed, converted, exposed == 0 ? 0.0 : (double) converted / exposed);
    }
}
