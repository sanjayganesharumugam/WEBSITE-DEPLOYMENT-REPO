package com.restaurantelegance.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record InventoryRequest(@NotBlank @Size(max = 120) String name,
                               @NotBlank @Size(max = 30) String unit,
                               @NotNull @DecimalMin("0.0") BigDecimal quantity,
                               @Min(0) int lowStockThreshold) {
}
