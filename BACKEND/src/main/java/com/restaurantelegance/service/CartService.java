package com.restaurantelegance.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.restaurantelegance.dto.CartLineResponse;
import com.restaurantelegance.dto.CartRequest;
import com.restaurantelegance.entity.CartItem;
import com.restaurantelegance.entity.Dish;
import com.restaurantelegance.entity.User;
import com.restaurantelegance.exception.ResourceNotFoundException;
import com.restaurantelegance.repository.CartItemRepository;
import com.restaurantelegance.repository.DishRepository;
import com.restaurantelegance.repository.UserRepository;

@Service
public class CartService {
    private final CartItemRepository cart;
    private final DishRepository dishes;
    private final UserRepository users;
    public CartService(CartItemRepository cart, DishRepository dishes, UserRepository users) {
        this.cart = cart; this.dishes = dishes; this.users = users;
    }

    public List<CartLineResponse> get(String email) {
        Long userId = user(email).getId();
        return cart.findByUserIdOrderById(userId).stream().map(this::line).toList();
    }

    @Transactional
    public List<CartLineResponse> add(String email, CartRequest request) {
        User user = user(email);
        Dish dish = dishes.findById(request.dishId()).orElseThrow(() -> new ResourceNotFoundException("Dish not found"));
        if (!dish.isAvailable()) throw new IllegalArgumentException("Dish is not currently available");
        CartItem item = cart.findByUserIdAndDishId(user.getId(), dish.getId()).orElseGet(CartItem::new);
        item.setUser(user); item.setDish(dish);
        item.setQuantity(item.getQuantity() + request.quantity());
        cart.save(item);
        return get(email);
    }

    @Transactional
    public List<CartLineResponse> update(String email, Long dishId, int quantity) {
        if (quantity < 1) throw new IllegalArgumentException("Quantity must be at least 1");
        CartItem item = cart.findByUserIdAndDishId(user(email).getId(), dishId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));
        item.setQuantity(quantity);
        cart.save(item);
        return get(email);
    }

    @Transactional
    public List<CartLineResponse> remove(String email, Long dishId) {
        CartItem item = cart.findByUserIdAndDishId(user(email).getId(), dishId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));
        cart.delete(item);
        return get(email);
    }

    public List<CartItem> items(Long userId) {
    return cart.findByUserIdOrderById(userId);
}

public void clear(Long userId) {
    cart.deleteByUserId(userId);
}

public void clearPurchasedItems(Long userId, List<Long> dishIds) {
    if (dishIds != null && !dishIds.isEmpty()) {
        cart.deleteByUserIdAndDishIdIn(userId, dishIds);
    }
}
    private User user(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
    private CartLineResponse line(CartItem item) {
        BigDecimal unit = item.getDish().getPrice();
        return new CartLineResponse(item.getDish().getId(), item.getDish().getName(), item.getDish().getImageUrl(),
                unit, item.getQuantity(), unit.multiply(BigDecimal.valueOf(item.getQuantity())));
    }
}
