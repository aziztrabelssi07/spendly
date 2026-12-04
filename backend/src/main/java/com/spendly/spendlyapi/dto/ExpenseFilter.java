package com.spendly.spendlyapi.dto;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Locale;

/**
 * X-03: what the user typed or picked to narrow the history. Every field is optional; the ones
 * that are given must all match.
 *
 * @param query        text searched in the merchant and in the category name (accents and case ignored)
 * @param categoryCode exact category
 * @param from         first day (included)
 * @param to           last day (included)
 * @param minAmount    smallest total (included)
 * @param maxAmount    largest total (included)
 */
public record ExpenseFilter(String query, String categoryCode, LocalDate from, LocalDate to,
                            BigDecimal minAmount, BigDecimal maxAmount) {

    public static ExpenseFilter none() {
        return new ExpenseFilter(null, null, null, null, null, null);
    }

    /** A filter that cannot match anything is a mistake of the caller, not an empty result. */
    public boolean isConsistent() {
        boolean datesOk = from == null || to == null || !from.isAfter(to);
        boolean amountsOk = minAmount == null || maxAmount == null || minAmount.compareTo(maxAmount) <= 0;
        return datesOk && amountsOk;
    }

    public boolean matches(String merchant, String category, String categoryName,
                           LocalDate date, BigDecimal total) {
        if (categoryCode != null && !categoryCode.isBlank()
                && !categoryCode.strip().equalsIgnoreCase(category)) {
            return false;
        }
        if (from != null && (date == null || date.isBefore(from))) return false;
        if (to != null && (date == null || date.isAfter(to))) return false;
        if (minAmount != null && (total == null || total.compareTo(minAmount) < 0)) return false;
        if (maxAmount != null && (total == null || total.compareTo(maxAmount) > 0)) return false;

        if (query != null && !query.isBlank()) {
            String needle = fold(query);
            if (!fold(merchant).contains(needle) && !fold(categoryName).contains(needle)) {
                return false;
            }
        }
        return true;
    }

    /** Lower case without accents, so "cafe" finds "Café". */
    static String fold(String text) {
        if (text == null) return "";
        String decomposed = Normalizer.normalize(text.strip(), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
