package com.spendly.spendlyapi.controller;

import com.spendly.spendlyapi.dto.LanguageResponse;
import com.spendly.spendlyapi.service.LanguageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class LanguageController {

    private final LanguageService languageService;

    @GetMapping("/languages")
    public List<LanguageResponse> list() {
        return languageService.listActive();
    }
}