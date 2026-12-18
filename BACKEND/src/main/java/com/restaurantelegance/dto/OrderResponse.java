package com.restaurantelegance.dto;

import com.restaurantelegance.enums.OrderStatus;
import com.restaurantelegance.enums.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(Long id, Instant createdAt, OrderStatus status, PaymentStatus paymentStatus,
                            BigDecimal total, String razorpayOrderId, List<OrderItemResponse> items) {
}
