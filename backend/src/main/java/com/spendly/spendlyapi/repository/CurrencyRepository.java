package com.spendly.spendlyapi.repository;

import com.spendly.spendlyapi.entity.Currency;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CurrencyRepository extends JpaRepository<Currency, Long> {

    Optional<Currency> findByCode(String code);
    List<Currency> findByActiveTrueOrderByCodeAsc();
    Optional<Currency> findByCodeIgnoreCase(String code);
}