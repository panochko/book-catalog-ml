package ru.itmo.catalog.service;

/**
 * Статистика сравнения двух долей (конверсий) без внешних зависимостей.
 */
public final class ExperimentStats {

    private static final double Z_95 = 1.959963984540054;

    private ExperimentStats() {
    }

    /**
     * Доверительный интервал.
     *
     * @param low  нижняя граница
     * @param high верхняя граница
     */
    public record Interval(double low, double high) {
    }

    /**
     * Двусторонний p-value z-теста для разности двух долей с объединённой дисперсией.
     *
     * @param x1 успехи в первой группе
     * @param n1 размер первой группы, больше нуля
     * @param x2 успехи во второй группе
     * @param n2 размер второй группы, больше нуля
     * @return p-value; 1, если дисперсия нулевая
     */
    public static double pValue(long x1, long n1, long x2, long n2) {
        double pooled = (double) (x1 + x2) / (n1 + n2);
        double se = Math.sqrt(pooled * (1 - pooled) * (1.0 / n1 + 1.0 / n2));
        if (se == 0) {
            return 1.0;
        }
        double z = Math.abs((double) x2 / n2 - (double) x1 / n1) / se;
        return erfc(z / Math.sqrt(2));
    }

    /**
     * 95% доверительный интервал разности долей p2 − p1 (формула Вальда с раздельными дисперсиями).
     *
     * @param x1 успехи в первой группе
     * @param n1 размер первой группы, больше нуля
     * @param x2 успехи во второй группе
     * @param n2 размер второй группы, больше нуля
     * @return интервал разности
     */
    public static Interval differenceInterval(long x1, long n1, long x2, long n2) {
        double p1 = (double) x1 / n1;
        double p2 = (double) x2 / n2;
        double margin = Z_95 * Math.sqrt(p1 * (1 - p1) / n1 + p2 * (1 - p2) / n2);
        return new Interval(p2 - p1 - margin, p2 - p1 + margin);
    }

    /**
     * Дополнительная функция ошибок для x ≥ 0, аппроксимация Абрамовица и Стегуна 7.1.26 (погрешность до 1.5e-7).
     *
     * @param x аргумент, не меньше нуля
     * @return значение erfc(x)
     */
    static double erfc(double x) {
        double t = 1 / (1 + 0.3275911 * x);
        double poly = ((((1.061405429 * t - 1.453152027) * t + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t;
        return poly * Math.exp(-x * x);
    }
}
