package com.restaurantelegance.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record QrPaymentResponse(
        Long orderId,
        String qrCodeId,
        String qrImageUrl,
        BigDecimal amount,
        String currency,
        Instant expiresAt,
        String attemptStatus) {
}
