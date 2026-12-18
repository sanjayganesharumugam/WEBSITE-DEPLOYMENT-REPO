package com.restaurantelegance.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.restaurantelegance.entity.PaymentAttempt;

public interface PaymentAttemptRepository extends JpaRepository<PaymentAttempt, Long> {
    List<PaymentAttempt> findByOrder_Id(Long orderId);

    Optional<PaymentAttempt> findByRazorpayQrCodeId(String razorpayQrCodeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from PaymentAttempt a where a.razorpayQrCodeId = :qrCodeId")
    Optional<PaymentAttempt> findLockedByRazorpayQrCodeId(
            @Param("qrCodeId") String qrCodeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from PaymentAttempt a where a.id = :attemptId")
    Optional<PaymentAttempt> findLockedById(@Param("attemptId") Long attemptId);

    Optional<PaymentAttempt> findByRazorpayPaymentId(String razorpayPaymentId);

    List<PaymentAttempt> findByOrder_IdAndAttemptStatus(Long orderId, String attemptStatus);

    default List<PaymentAttempt> findActiveByOrderId(Long orderId) {
        return findByOrder_IdAndAttemptStatus(orderId, "ACTIVE");
    }
}
