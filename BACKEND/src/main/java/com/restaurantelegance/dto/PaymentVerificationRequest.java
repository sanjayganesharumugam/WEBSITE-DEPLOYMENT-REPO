package com.restaurantelegance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PaymentVerificationRequest(@NotNull Long orderId,
                                        @NotBlank String razorpayPaymentId,
                                        @NotBlank String razorpayOrderId,
                                        @NotBlank String razorpaySignature) {
}
