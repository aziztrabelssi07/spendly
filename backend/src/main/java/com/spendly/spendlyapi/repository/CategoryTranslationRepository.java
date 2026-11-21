package com.spendly.spendlyapi.repository;

import com.spendly.spendlyapi.entity.CategoryTranslation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CategoryTranslationRepository extends JpaRepository<CategoryTranslation, Long> {

    Optional<CategoryTranslation> findByCategoryIdAndLanguageId(Long categoryId, Long languageId);

    @Query("select t from CategoryTranslation t join fetch t.category c "
            + "where t.language.id = :languageId order by c.id")
    List<CategoryTranslation> findAllForLanguage(@Param("languageId") Long languageId);
}
