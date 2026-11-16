package com.spendly.spendlyapi.service;

import java.nio.file.Path;

public interface OcrService {
    String read(Path image) throws Exception;
}