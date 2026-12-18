package com.restaurantelegance.controller;

import com.restaurantelegance.dto.OrderResponse;
import com.restaurantelegance.service.OrderService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;
    public OrderController(OrderService orders) { this.orders = orders; }
    @GetMapping public List<OrderResponse> mine(Authentication auth) { return orders.mine(auth.getName()); }
    @PostMapping public OrderResponse place(Authentication auth,
                                             @RequestParam(defaultValue = "false") boolean cashOnDelivery) {
        return orders.place(auth.getName(), cashOnDelivery);
    }
}
