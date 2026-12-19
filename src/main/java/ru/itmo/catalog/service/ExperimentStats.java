package ru.itmo.catalog.service;

/**
 * Statistics for comparing two proportions (conversions) without external dependencies.
 */
public final class ExperimentStats {

    private static final double Z_95 = 1.959963984540054;

    private ExperimentStats() {
    }

    /**
     * Confidence interval.
     *
     * @param low  lower bound
     * @param high upper bound
     */
    public record Interval(double low, double high) {
    }

    /**
     * Two-sided p-value of the z-test for the difference of two proportions with pooled variance.
     *
     * @param x1 successes in the first group
     * @param n1 size of the first group, greater than zero
     * @param x2 successes in the second group
     * @param n2 size of the second group, greater than zero
     * @return p-value; 1 if the variance is zero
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
     * 95% confidence interval of the proportion difference p2 − p1 (Wald formula with unpooled variances).
     *
     * @param x1 successes in the first group
     * @param n1 size of the first group, greater than zero
     * @param x2 successes in the second group
     * @param n2 size of the second group, greater than zero
     * @return interval of the difference
     */
    public static Interval differenceInterval(long x1, long n1, long x2, long n2) {
        double p1 = (double) x1 / n1;
        double p2 = (double) x2 / n2;
        double margin = Z_95 * Math.sqrt(p1 * (1 - p1) / n1 + p2 * (1 - p2) / n2);
        return new Interval(p2 - p1 - margin, p2 - p1 + margin);
    }

    /**
     * Complementary error function for x ≥ 0, Abramowitz and Stegun approximation 7.1.26 (error up to 1.5e-7).
     *
     * @param x argument, not less than zero
     * @return the value of erfc(x)
     */
    static double erfc(double x) {
        double t = 1 / (1 + 0.3275911 * x);
        double poly = ((((1.061405429 * t - 1.453152027) * t + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t;
        return poly * Math.exp(-x * x);
    }
}
