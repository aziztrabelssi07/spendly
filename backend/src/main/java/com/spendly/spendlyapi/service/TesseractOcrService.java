
package com.spendly.spendlyapi.service;

import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.file.Path;

@Service
public class TesseractOcrService implements OcrService {

    private final String tessdataPath;
    private final String languages;

    public TesseractOcrService(
            @Value("${app.ocr.tessdata-path}") String tessdataPath,
            @Value("${app.ocr.languages}") String languages) {
        this.tessdataPath = tessdataPath;
        this.languages = languages;
    }

    @Override
    public String read(Path image) throws TesseractException {

        Tesseract tesseract = new Tesseract();

        tesseract.setDatapath(tessdataPath);
        tesseract.setLanguage(languages);

        // OCR configuration
        tesseract.setPageSegMode(6);
        tesseract.setOcrEngineMode(1);

        // Improve spacing and resolution interpretation
        tesseract.setVariable("preserve_interword_spaces", "1");
        tesseract.setVariable("user_defined_dpi", "300");

        return tesseract.doOCR(image.toFile());
    }
}
