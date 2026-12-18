package com.restaurantelegance.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record FeedbackRequest(@NotNull Long orderId, @Min(1) @Max(5) int rating,
                              @NotBlank @Size(max = 2000) String comments) {
}
