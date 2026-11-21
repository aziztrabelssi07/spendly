package com.spendly.spendlyapi.dto;

import com.spendly.spendlyapi.entity.CategoryTranslation;

public record CategoryResponse(String code, String name) {
    public static CategoryResponse from(CategoryTranslation t) {
        return new CategoryResponse(t.getCategory().getCode(), t.getName());
    }
}
