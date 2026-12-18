package com.restaurantelegance.controller;

import com.restaurantelegance.dto.OrderResponse;
import com.restaurantelegance.dto.OrderStatusRequest;
import com.restaurantelegance.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final OrderService orders;
    public AdminController(OrderService orders) { this.orders = orders; }
    @GetMapping("/orders") public List<OrderResponse> orders() { return orders.all(); }
    @PatchMapping("/orders/{id}/status")
    public OrderResponse updateOrder(@PathVariable Long id, @Valid @RequestBody OrderStatusRequest request) {
        return orders.updateStatus(id, request.status());
    }
}
