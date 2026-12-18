package com.restaurantelegance.dto;

import java.math.BigDecimal;

public record CartLineResponse(Long dishId, String name, String imageUrl, BigDecimal unitPrice,
                               int quantity, BigDecimal lineTotal) {
}
