package com.spendly.spendlyapi.dto;

public record LoginResponse(String token, UserResponse user) {}