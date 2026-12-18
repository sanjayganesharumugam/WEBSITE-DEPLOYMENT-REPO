package com.restaurantelegance.repository;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.restaurantelegance.entity.PaymentWebhookEvent;

public interface PaymentWebhookEventRepository extends JpaRepository<PaymentWebhookEvent, Long> {
    Optional<PaymentWebhookEvent> findByRazorpayEventId(String razorpayEventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from PaymentWebhookEvent e where e.razorpayEventId = :eventId")
    Optional<PaymentWebhookEvent> findLockedByRazorpayEventId(
            @Param("eventId") String eventId);

    boolean existsByRazorpayEventId(String razorpayEventId);
}
