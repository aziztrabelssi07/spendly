package com.spendly.app.ui.review

import com.spendly.app.data.model.ExpenseItemRequest
import com.spendly.app.data.model.ExpenseRequest
import com.spendly.app.data.model.ExpenseResponse
import java.math.BigDecimal
import java.time.LocalDate

/** The text boxes of one item row, kept as plain text while the user types. */
data class ItemDraft(val name: String, val quantity: String, val price: String)

/** Everything the user can edit on the review screen, kept as text until saving. */
data class ReviewDraft(
    val merchant: String,
    val date: LocalDate?,
    val total: String,
    val tax: String,
    val currencyCode: String?,
    val categoryCode: String?,
    val items: List<ItemDraft>
)

/** Same tolerance as the backend (Expense.TOLERANCE): receipts round to the cent. */
private val TOLERANCE = BigDecimal("0.02")

/** "12,5" and "12.5" both work. Empty, invalid or negative text gives null. */
fun String.toAmount(): BigDecimal? =
    trim().replace(',', '.').toBigDecimalOrNull()?.takeIf { it.signum() >= 0 }

/** 5.000 -> "5", 12.500 -> "12.5": what the user sees in the edit box. */
fun BigDecimal.toInput(): String {
    val stripped = stripTrailingZeros()
    return (if (stripped.scale() < 0) stripped.setScale(0) else stripped).toPlainString()
}

fun ItemDraft.quantityValue(): Int = quantity.trim().toIntOrNull()?.coerceIn(1, 9999) ?: 1

fun ExpenseResponse.toDraft() = ReviewDraft(
    merchant = merchant.orEmpty(),
    date = date?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    total = totalAmount?.toInput().orEmpty(),
    tax = taxAmount?.toInput().orEmpty(),
    currencyCode = currencyCode,
    categoryCode = categoryCode,
    items = items.map {
        ItemDraft(it.name, it.quantity.toString(), it.price?.toInput().orEmpty())
    }
)

/**
 * V-03: does the total match the items (+ taxes)? Same rule as the backend.
 * Prices that already include tax are accepted, so we compare with and without taxes.
 * If we cannot check (no total, no items, a price missing), there is no warning.
 */
fun ReviewDraft.isInconsistent(): Boolean {
    val totalValue = total.toAmount() ?: return false
    val lines = items.filter { it.name.isNotBlank() }
    if (lines.isEmpty()) return false

    var sum = BigDecimal.ZERO
    for (line in lines) {
        val price = line.price.toAmount() ?: return false
        sum += price * line.quantityValue().toBigDecimal()
    }
    val taxValue = tax.toAmount() ?: BigDecimal.ZERO
    val matchesWithTax = (totalValue - (sum + taxValue)).abs() <= TOLERANCE
    val matchesWithoutTax = (totalValue - sum).abs() <= TOLERANCE
    return !(matchesWithTax || matchesWithoutTax)
}

/** V-02: the minimum data needed to save. */
fun ReviewDraft.hasMinimumData(): Boolean = date != null && total.toAmount() != null

/** Builds the request. Item rows without a name are ignored. */
fun ReviewDraft.toRequest() = ExpenseRequest(
    merchant = merchant.trim().ifBlank { null },
    date = date?.toString(),
    totalAmount = total.toAmount(),
    taxAmount = tax.toAmount(),
    currencyCode = currencyCode,
    categoryCode = categoryCode,
    items = items.filter { it.name.isNotBlank() }.map {
        ExpenseItemRequest(it.name.trim(), it.quantityValue(), it.price.toAmount())
    }
)
