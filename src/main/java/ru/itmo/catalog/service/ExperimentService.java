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
 * A/B-эксперимент с рекомендациями: детерминированное разбиение пользователей и расчёт итогов.
 * Единица анализа — пользователь; в эксперименте участвуют пользователи с историей, анализ по назначенной группе.
 */
@Service
public class ExperimentService {

    private static final String SALT = "recommendations-v1";
    private static final double ALPHA = 0.05;

    private final ExposureRepository exposures;
    private final InteractionRepository interactions;
    private final int treatmentPercent;

    /**
     * Создаёт сервис.
     *
     * @param exposures        репозиторий участников
     * @param interactions     репозиторий взаимодействий
     * @param treatmentPercent доля пользователей в тестовой группе, от 0 до 100
     */
    public ExperimentService(ExposureRepository exposures, InteractionRepository interactions,
                             @Value("${experiment.treatment-percent:50}") int treatmentPercent) {
        this.exposures = exposures;
        this.interactions = interactions;
        this.treatmentPercent = treatmentPercent;
    }

    /**
     * Назначает пользователя в группу по хешу идентификатора: один и тот же пользователь всегда в одной группе.
     *
     * @param userId идентификатор пользователя
     * @return группа
     */
    public Variant assign(String userId) {
        byte[] key = (SALT + ":" + userId).getBytes(StandardCharsets.UTF_8);
        long bucket = Math.floorMod(UUID.nameUUIDFromBytes(key).getMostSignificantBits(), 100L);
        return bucket < treatmentPercent ? Variant.TREATMENT : Variant.CONTROL;
    }

    /**
     * Фиксирует первый показ рекомендаций пользователю; повторные и параллельные вызовы игнорируются.
     *
     * @param userId  идентификатор пользователя
     * @param variant группа пользователя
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
     * Считает итоги эксперимента.
     *
     * @return конверсии групп, прирост, p-value и доверительный интервал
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
