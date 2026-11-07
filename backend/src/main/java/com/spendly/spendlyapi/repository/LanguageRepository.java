package com.spendly.spendlyapi.repository;

import com.spendly.spendlyapi.entity.Language;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LanguageRepository extends JpaRepository<Language, Long> {

    Optional<Language> findByCode(String code);
    List<Language> findByActiveTrueOrderByNameAsc();
}