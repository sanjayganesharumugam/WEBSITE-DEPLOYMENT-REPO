package com.restaurantelegance.controller;

import com.restaurantelegance.dto.CartLineResponse;
import com.restaurantelegance.dto.CartRequest;
import com.restaurantelegance.service.CartService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/cart")
public class CartController {
    private final CartService cart;
    public CartController(CartService cart) { this.cart = cart; }
    @GetMapping public List<CartLineResponse> get(Authentication auth) { return cart.get(auth.getName()); }
    @PostMapping public List<CartLineResponse> add(Authentication auth, @Valid @RequestBody CartRequest request) {
        return cart.add(auth.getName(), request);
    }
    @PutMapping("/{dishId}") public List<CartLineResponse> update(Authentication auth, @PathVariable Long dishId,
                                                                  @RequestParam int quantity) {
        return cart.update(auth.getName(), dishId, quantity);
    }
    @DeleteMapping("/{dishId}") public List<CartLineResponse> remove(Authentication auth, @PathVariable Long dishId) {
        return cart.remove(auth.getName(), dishId);
    }
}
