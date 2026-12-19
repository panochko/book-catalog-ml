package ru.itmo.catalog.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import ru.itmo.catalog.domain.Exposure;
import ru.itmo.catalog.domain.Variant;
import ru.itmo.catalog.dto.ExperimentReport;
import ru.itmo.catalog.dto.VariantCount;
import ru.itmo.catalog.dto.VariantStats;
import ru.itmo.catalog.repository.ExposureRepository;
import ru.itmo.catalog.repository.InteractionRepository;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Recommendation A/B experiment: deterministic user split and result calculation.
 * The unit of analysis is the user; users with history take part, analyzed by assigned group.
 */
@Service
public class ExperimentService {

    private static final String SALT = "recommendations-v1";
    private static final double ALPHA = 0.05;

    private final ExposureRepository exposures;
    private final InteractionRepository interactions;
    private final int treatmentPercent;

    /**
     * Creates the service.
     *
     * @param exposures        participant repository
     * @param interactions     interaction repository
     * @param treatmentPercent share of users in the treatment group, from 0 to 100
     */
    public ExperimentService(ExposureRepository exposures, InteractionRepository interactions,
                             @Value("${experiment.treatment-percent:50}") int treatmentPercent) {
        this.exposures = exposures;
        this.interactions = interactions;
        this.treatmentPercent = treatmentPercent;
    }

    /**
     * Assigns a user to a group by a hash of the identifier: the same user is always in the same group.
     *
     * @param userId user identifier
     * @return the group
     */
    public Variant assign(String userId) {
        byte[] key = (SALT + ":" + userId).getBytes(StandardCharsets.UTF_8);
        long bucket = Math.floorMod(UUID.nameUUIDFromBytes(key).getMostSignificantBits(), 100L);
        return bucket < treatmentPercent ? Variant.TREATMENT : Variant.CONTROL;
    }

    /**
     * Records the first time recommendations are shown to a user; repeated and concurrent calls are ignored.
     *
     * @param userId  user identifier
     * @param variant user's group
     */
    public void recordExposure(String userId, Variant variant) {
        if (exposures.existsByUserIdAndVariant(userId, variant)) {
            return;
        }
        try {
            exposures.save(Exposure.builder().userId(userId).variant(variant).createdAt(Instant.now()).build());
        } catch (DataIntegrityViolationException ignored) {
            return;
        }
    }

    /**
     * Computes the experiment results.
     *
     * @return group conversions, lift, p-value and confidence interval
     */
    public ExperimentReport report() {
        Map<Variant, Long> exposed = counts(exposures.exposedUsers());
        Map<Variant, Long> converted = counts(interactions.convertedUsers());
        VariantStats control = stats(Variant.CONTROL, exposed, converted);
        VariantStats treatment = stats(Variant.TREATMENT, exposed, converted);
        List<VariantStats> variants = List.of(control, treatment);
        if (control.exposedUsers() == 0 || treatment.exposedUsers() == 0) {
            return new ExperimentReport(variants, null, null, null, null, null, false);
        }
        double lift = treatment.conversionRate() - control.conversionRate();
        double pValue = ExperimentStats.pValue(control.convertedUsers(), control.exposedUsers(),
                treatment.convertedUsers(), treatment.exposedUsers());
        ExperimentStats.Interval interval = ExperimentStats.differenceInterval(control.convertedUsers(),
                control.exposedUsers(), treatment.convertedUsers(), treatment.exposedUsers());
        Double relative = control.conversionRate() == 0 ? null : lift / control.conversionRate();
        return new ExperimentReport(variants, lift, relative, pValue, interval.low(), interval.high(),
                pValue < ALPHA);
    }

    private static VariantStats stats(Variant variant, Map<Variant, Long> exposed, Map<Variant, Long> converted) {
        return VariantStats.of(variant, exposed.getOrDefault(variant, 0L), converted.getOrDefault(variant, 0L));
    }

    private static Map<Variant, Long> counts(List<VariantCount> rows) {
        return rows.stream().collect(Collectors.toMap(VariantCount::variant, VariantCount::users));
    }
}
