package com.spendly.spendlyapi.dto;

import com.spendly.spendlyapi.entity.Language;

public record LanguageResponse(String code, String name, String nativeName, boolean rtl) {
    public static LanguageResponse from(Language language) {
        return new LanguageResponse(
                language.getCode(),
                language.getName(),
                language.getNativeName(),
                language.isRtl()
        );
    }
}