package com.spendly.spendlyapi.controller;

import com.spendly.spendlyapi.dto.StatisticsResponse;
import com.spendly.spendlyapi.service.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class StatisticsController {

    private final StatisticsService statisticsService;

    /** ST-01, ST-02, ST-04: validated spending for a week, month or year, by category. */
    @GetMapping("/statistics")
    public StatisticsResponse statistics(@AuthenticationPrincipal Jwt jwt,
                                         @RequestParam(defaultValue = "MONTH") String period,
                                         @RequestParam(defaultValue = "0") int offset,
                                         @RequestParam(required = false) String currency) {
        return statisticsService.compute(Long.valueOf(jwt.getSubject()), period, offset, currency);
    }
}
