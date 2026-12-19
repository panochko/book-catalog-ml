package ru.itmo.catalog.web;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.catalog.dto.ExperimentReport;
import ru.itmo.catalog.service.ExperimentService;

/**
 * REST controller for A/B experiment results.
 */
@RestController
@RequestMapping("/api/experiments")
@RequiredArgsConstructor
public class ExperimentController {

    private final ExperimentService experiments;

    /**
     * Returns the results of the recommendation experiment.
     *
     * @return group conversions, lift, p-value and confidence interval
     */
    @GetMapping("/recommendations")
    public ExperimentReport recommendations() {
        return experiments.report();
    }
}
