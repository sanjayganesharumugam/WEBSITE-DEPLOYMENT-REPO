
package com.restaurantelegance.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.restaurantelegance.entity.CartItem;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    List<CartItem> findByUserIdOrderById(Long userId);
    Optional<CartItem> findByUserIdAndDishId(Long userId, Long dishId);
    void deleteByUserId(Long userId);
    void deleteByUserIdAndDishIdIn(Long userId, Collection<Long> dishIds);
}
