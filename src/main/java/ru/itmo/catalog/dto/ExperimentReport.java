package ru.itmo.catalog.dto;

import java.util.List;

/**
 * Итоги A/B-эксперимента: тестовая группа (персональные рекомендации) против контрольной (популярные книги).
 * Сравнение показателей {@code null}, пока в одной из групп нет пользователей.
 *
 * @param variants     показатели групп
 * @param absoluteLift разность конверсий TREATMENT − CONTROL
 * @param relativeLift относительный прирост конверсии; {@code null}, если конверсия контроля нулевая
 * @param pValue       двусторонний p-value z-теста для двух долей
 * @param ciLow        нижняя граница 95% доверительного интервала разности конверсий
 * @param ciHigh       верхняя граница 95% доверительного интервала разности конверсий
 * @param significant  значима ли разница на уровне 5%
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
