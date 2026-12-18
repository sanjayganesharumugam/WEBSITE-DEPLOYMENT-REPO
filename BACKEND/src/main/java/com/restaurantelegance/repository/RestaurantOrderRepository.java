package com.restaurantelegance.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.restaurantelegance.entity.RestaurantOrder;
import com.restaurantelegance.enums.PaymentStatus;

public interface RestaurantOrderRepository extends JpaRepository<RestaurantOrder, Long> {
    List<RestaurantOrder> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<RestaurantOrder> findByIdAndUserId(Long id, Long userId);

    List<RestaurantOrder> findAllByRazorpayOrderId(String razorpayOrderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from RestaurantOrder o where o.id = :orderId")
    Optional<RestaurantOrder> findLockedById(@Param("orderId") Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from RestaurantOrder o where o.id = :orderId and o.user.id = :userId")
    Optional<RestaurantOrder> findByIdAndUserIdForUpdate(
            @Param("orderId") Long orderId,
            @Param("userId") Long userId);

    List<RestaurantOrder> findByUserIdAndPaymentStatusOrderByCreatedAtDesc(
        Long userId, PaymentStatus paymentStatus);
}