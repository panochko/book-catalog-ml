package ru.itmo.catalog.service;

import org.junit.jupiter.api.Test;
import ru.itmo.catalog.domain.Variant;
import ru.itmo.catalog.dto.ExperimentReport;
import ru.itmo.catalog.dto.VariantCount;
import ru.itmo.catalog.repository.ExposureRepository;
import ru.itmo.catalog.repository.InteractionRepository;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ExperimentServiceTest {

    private final ExposureRepository exposures = mock(ExposureRepository.class);
    private final InteractionRepository interactions = mock(InteractionRepository.class);
    private final ExperimentService service = new ExperimentService(exposures, interactions, 50);

    @Test
    void assignmentIsStablePerUser() {
        assertThat(service.assign("user-1")).isEqualTo(service.assign("user-1"));
    }

    @Test
    void splitIsRoughlyEven() {
        long treatment = IntStream.range(0, 10_000)
                .mapToObj(i -> service.assign("user-" + i))
                .filter(variant -> variant == Variant.TREATMENT)
                .count();
        assertThat(treatment).isBetween(4_700L, 5_300L);
    }

    @Test
    void treatmentPercentIsRespected() {
        ExperimentService nobody = new ExperimentService(exposures, interactions, 0);
        ExperimentService everybody = new ExperimentService(exposures, interactions, 100);
        assertThat(IntStream.range(0, 200).mapToObj(i -> nobody.assign("u" + i)))
                .containsOnly(Variant.CONTROL);
        assertThat(IntStream.range(0, 200).mapToObj(i -> everybody.assign("u" + i)))
                .containsOnly(Variant.TREATMENT);
    }

    @Test
    void reportComputesRatesLiftAndSignificance() {
        when(exposures.exposedUsers()).thenReturn(List.of(
                new VariantCount(Variant.CONTROL, 1000L), new VariantCount(Variant.TREATMENT, 1000L)));
        when(interactions.convertedUsers()).thenReturn(List.of(
                new VariantCount(Variant.CONTROL, 100L), new VariantCount(Variant.TREATMENT, 130L)));

        ExperimentReport report = service.report();

        assertThat(report.variants().get(0).conversionRate()).isCloseTo(0.10, within(1e-9));
        assertThat(report.variants().get(1).conversionRate()).isCloseTo(0.13, within(1e-9));
        assertThat(report.absoluteLift()).isCloseTo(0.03, within(1e-9));
        assertThat(report.relativeLift()).isCloseTo(0.30, within(1e-9));
        assertThat(report.pValue()).isCloseTo(0.035488, within(1e-5));
        assertThat(report.ciLow()).isPositive();
        assertThat(report.significant()).isTrue();
    }

    @Test
    void smallDifferenceIsNotSignificant() {
        when(exposures.exposedUsers()).thenReturn(List.of(
                new VariantCount(Variant.CONTROL, 100L), new VariantCount(Variant.TREATMENT, 100L)));
        when(interactions.convertedUsers()).thenReturn(List.of(
                new VariantCount(Variant.CONTROL, 10L), new VariantCount(Variant.TREATMENT, 13L)));

        ExperimentReport report = service.report();

        assertThat(report.significant()).isFalse();
        assertThat(report.ciLow()).isNegative();
        assertThat(report.ciHigh()).isPositive();
    }

    @Test
    void reportWithoutExposuresHasNoComparison() {
        when(exposures.exposedUsers()).thenReturn(List.of(new VariantCount(Variant.CONTROL, 5L)));
        when(interactions.convertedUsers()).thenReturn(List.of());

        ExperimentReport report = service.report();

        assertThat(report.pValue()).isNull();
        assertThat(report.absoluteLift()).isNull();
        assertThat(report.significant()).isFalse();
        assertThat(report.variants().get(1).exposedUsers()).isZero();
    }
}
