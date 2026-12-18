package com.restaurantelegance.repository;

import com.restaurantelegance.entity.Feedback;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {
    boolean existsByOrderId(Long orderId);
}
