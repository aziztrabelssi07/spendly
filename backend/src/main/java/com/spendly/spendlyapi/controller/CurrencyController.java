package com.spendly.spendlyapi.controller;

import com.spendly.spendlyapi.dto.CurrencyResponse;
import com.spendly.spendlyapi.service.CurrencyService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class CurrencyController {

    private final CurrencyService currencyService;

    @GetMapping("/currencies")
    public List<CurrencyResponse> list() {
        return currencyService.listActive();
    }
}