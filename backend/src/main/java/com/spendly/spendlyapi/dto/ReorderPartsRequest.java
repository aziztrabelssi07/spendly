package com.spendly.spendlyapi.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** S-03: the part ids in the order the user wants them. */
public record ReorderPartsRequest(@NotNull @Size(min = 1, max = 20) List<Long> partIds) {}
