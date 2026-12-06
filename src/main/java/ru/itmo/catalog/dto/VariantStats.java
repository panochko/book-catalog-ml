package ru.itmo.catalog.dto;

import ru.itmo.catalog.domain.Variant;

/**
 * Показатели одной группы эксперимента.
 *
 * @param variant         группа
 * @param exposedUsers    пользователи, которым показали рекомендации
 * @param convertedUsers  пользователи, перешедшие хотя бы в одну рекомендованную книгу после показа
 * @param conversionRate  доля конвертировавшихся
 */
public record VariantStats(Variant variant, long exposedUsers, long convertedUsers, double conversionRate) {

    /**
     * Считает конверсию группы.
     *
     * @param variant   группа
     * @param exposed   число пользователей с показом
     * @param converted число пользователей с переходом
     * @return показатели группы
     */
    public static VariantStats of(Variant variant, long exposed, long converted) {
        return new VariantStats(variant, exposed, converted, exposed == 0 ? 0.0 : (double) converted / exposed);
    }
}
