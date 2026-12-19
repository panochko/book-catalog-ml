package ru.itmo.catalog.dto;

import ru.itmo.catalog.domain.Variant;

/**
 * Number of unique users in an experiment group.
 *
 * @param variant group
 * @param users   number of users
 */
public record VariantCount(Variant variant, Long users) {
}
