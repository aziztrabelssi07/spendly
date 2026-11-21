package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.ExtractionResult;

public interface ExtractionService {
    ExtractionResult extract(String ocrText);
}