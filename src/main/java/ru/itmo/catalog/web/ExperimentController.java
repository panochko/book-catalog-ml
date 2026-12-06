package ru.itmo.catalog.web;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.catalog.dto.ExperimentReport;
import ru.itmo.catalog.service.ExperimentService;

/**
 * REST-контроллер итогов A/B-эксперимента.
 */
@RestController
@RequestMapping("/api/experiments")
@RequiredArgsConstructor
public class ExperimentController {

    private final ExperimentService experiments;

    /**
     * Возвращает итоги эксперимента с рекомендациями.
     *
     * @return конверсии групп, прирост, p-value и доверительный интервал
     */
    @GetMapping("/recommendations")
    public ExperimentReport recommendations() {
        return experiments.report();
    }
}
