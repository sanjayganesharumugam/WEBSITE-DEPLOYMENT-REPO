package com.restaurantelegance.service;

import com.restaurantelegance.entity.InventoryItem;
import com.restaurantelegance.entity.RestaurantOrder;
import com.restaurantelegance.enums.OrderStatus;
import com.restaurantelegance.repository.InventoryRepository;
import com.restaurantelegance.repository.RestaurantOrderRepository;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {
    private final RestaurantOrderRepository orders;
    private final InventoryRepository inventory;
    public AnalyticsService(RestaurantOrderRepository orders, InventoryRepository inventory) {
        this.orders = orders; this.inventory = inventory;
    }
    public Map<String, Object> summary() {
        var all = orders.findAll();
        BigDecimal revenue = all.stream().filter(order -> order.getStatus() != OrderStatus.CANCELLED)
                .map(RestaurantOrder::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Long> byStatus = all.stream().collect(Collectors.groupingBy(
                order -> order.getStatus().name(), Collectors.counting()));
        var lowStock = inventory.findAll().stream().filter(this::isLowStock).toList();
        return Map.of("orderCount", all.size(), "revenue", revenue, "ordersByStatus", byStatus,
                "lowStockCount", lowStock.size(), "lowStockItems", lowStock);
    }
    private boolean isLowStock(InventoryItem item) {
        return item.getQuantity().compareTo(BigDecimal.valueOf(item.getLowStockThreshold())) <= 0;
    }
}
