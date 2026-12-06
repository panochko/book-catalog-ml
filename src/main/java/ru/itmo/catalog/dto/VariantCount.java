package ru.itmo.catalog.dto;

import ru.itmo.catalog.domain.Variant;

/**
 * Число уникальных пользователей в группе эксперимента.
 *
 * @param variant группа
 * @param users   число пользователей
 */
public record VariantCount(Variant variant, Long users) {
}
