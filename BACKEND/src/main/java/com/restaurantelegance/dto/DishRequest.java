package com.restaurantelegance.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record DishRequest(@NotBlank @Size(max = 120) String name,
                          @Size(max = 2000) String description,
                          @NotBlank @Size(max = 80) String category,
                          @NotNull @DecimalMin("0.01") BigDecimal price,
                          @Size(max = 500) String imageUrl,
                          boolean available) {
}
