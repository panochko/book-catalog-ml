package ru.itmo.catalog.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ExperimentStatsTest {

    @Test
    void erfcMatchesReferenceValues() {
        assertThat(ExperimentStats.erfc(0.0)).isCloseTo(1.0, within(1e-6));
        assertThat(ExperimentStats.erfc(0.5)).isCloseTo(0.4795001222, within(1e-6));
        assertThat(ExperimentStats.erfc(1.0)).isCloseTo(0.1572992071, within(1e-6));
        assertThat(ExperimentStats.erfc(2.0)).isCloseTo(0.0046777350, within(1e-6));
    }

    @Test
    void pValueMatchesReferenceForKnownSample() {
        assertThat(ExperimentStats.pValue(100, 1000, 130, 1000)).isCloseTo(0.035488, within(1e-5));
    }

    @Test
    void pValueIsSymmetricInGroups() {
        assertThat(ExperimentStats.pValue(130, 1000, 100, 1000))
                .isCloseTo(ExperimentStats.pValue(100, 1000, 130, 1000), within(1e-12));
    }

    @Test
    void equalRatesGiveOne() {
        assertThat(ExperimentStats.pValue(100, 1000, 100, 1000)).isCloseTo(1.0, within(1e-6));
    }

    @Test
    void zeroVarianceGivesOne() {
        assertThat(ExperimentStats.pValue(0, 500, 0, 500)).isEqualTo(1.0);
    }

    @Test
    void intervalMatchesReferenceForKnownSample() {
        ExperimentStats.Interval interval = ExperimentStats.differenceInterval(100, 1000, 130, 1000);
        assertThat(interval.low()).isCloseTo(0.002068, within(1e-5));
        assertThat(interval.high()).isCloseTo(0.057932, within(1e-5));
    }

    @Test
    void intervalNarrowsWithMoreUsers() {
        ExperimentStats.Interval small = ExperimentStats.differenceInterval(10, 100, 13, 100);
        ExperimentStats.Interval large = ExperimentStats.differenceInterval(1000, 10_000, 1300, 10_000);
        assertThat(large.high() - large.low()).isLessThan(small.high() - small.low());
    }
}
