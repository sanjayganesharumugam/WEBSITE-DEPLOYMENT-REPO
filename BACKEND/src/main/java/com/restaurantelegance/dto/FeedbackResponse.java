package com.restaurantelegance.dto;

import java.time.Instant;

public record FeedbackResponse(Long id, Long orderId, int rating, String comments, Instant createdAt) {
}
