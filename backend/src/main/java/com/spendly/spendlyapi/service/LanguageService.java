package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.LanguageResponse;
import com.spendly.spendlyapi.repository.LanguageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LanguageService {

    private final LanguageRepository languageRepository;

    @Transactional(readOnly = true)
    public List<LanguageResponse> listActive() {
        return languageRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(LanguageResponse::from)
                .toList();
    }
}