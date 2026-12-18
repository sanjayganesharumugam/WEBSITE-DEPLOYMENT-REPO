package com.restaurantelegance.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CartRequest(@NotNull Long dishId, @Min(1) int quantity) {
}
