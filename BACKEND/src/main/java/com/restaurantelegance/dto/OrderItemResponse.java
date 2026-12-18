package com.restaurantelegance.dto;

import java.math.BigDecimal;

public record OrderItemResponse(String dishName, BigDecimal unitPrice, int quantity) {
}
