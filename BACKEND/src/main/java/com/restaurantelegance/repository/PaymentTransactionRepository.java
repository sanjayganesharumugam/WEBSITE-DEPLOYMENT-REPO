package com.restaurantelegance.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.restaurantelegance.entity.PaymentTransaction;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {
    Optional<PaymentTransaction> findByGatewayCodeAndGatewayPaymentId(
            String gatewayCode,
            String gatewayPaymentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from PaymentTransaction t where t.gatewayCode = :gatewayCode and t.gatewayPaymentId = :paymentId")
    Optional<PaymentTransaction> findLockedByGatewayCodeAndGatewayPaymentId(
            @Param("gatewayCode") String gatewayCode,
            @Param("paymentId") String paymentId);

    boolean existsByGatewayCodeAndGatewayPaymentId(
            String gatewayCode,
            String gatewayPaymentId);

    List<PaymentTransaction> findByOrderIdOrderByFirstSeenAtAsc(Long orderId);

    List<PaymentTransaction> findByPaymentAttemptIdOrderByFirstSeenAtAsc(Long paymentAttemptId);
}
