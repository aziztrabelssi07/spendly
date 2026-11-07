package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.CurrencyResponse;
import com.spendly.spendlyapi.repository.CurrencyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CurrencyService {

    private final CurrencyRepository currencyRepository;

    @Transactional(readOnly = true)
    public List<CurrencyResponse> listActive() {
        return currencyRepository.findByActiveTrueOrderByCodeAsc().stream()
                .map(CurrencyResponse::from)
                .toList();
    }
}