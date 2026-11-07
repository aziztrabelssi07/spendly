package com.spendly.spendlyapi.dto;

import com.spendly.spendlyapi.entity.Currency;

public record CurrencyResponse(String code, String symbol, String name) {
    public static CurrencyResponse from(Currency currency) {
        return new CurrencyResponse(currency.getCode(), currency.getSymbol(), currency.getName());
    }
}