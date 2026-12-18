package com.restaurantelegance.dto;

import com.restaurantelegance.enums.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record OrderStatusRequest(@NotNull OrderStatus status) {
}
