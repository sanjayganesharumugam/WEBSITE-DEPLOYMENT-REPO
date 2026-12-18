package com.restaurantelegance.service;

import com.restaurantelegance.entity.RestaurantOrder;
import com.restaurantelegance.enums.OrderStatus;
import com.restaurantelegance.repository.InventoryRepository;
import com.restaurantelegance.repository.RestaurantOrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {
    @Mock RestaurantOrderRepository orders;
    @Mock InventoryRepository inventory;
    @InjectMocks AnalyticsService analytics;

    @Test
    void revenueExcludesCancelledOrders() {
        RestaurantOrder completed = order(OrderStatus.DELIVERED, "120.00");
        RestaurantOrder cancelled = order(OrderStatus.CANCELLED, "80.00");
        when(orders.findAll()).thenReturn(List.of(completed, cancelled));
        when(inventory.findAll()).thenReturn(List.of());

        var result = analytics.summary();

        assertEquals(2, result.get("orderCount"));
        assertEquals(new BigDecimal("120.00"), result.get("revenue"));
    }

    private RestaurantOrder order(OrderStatus status, String total) {
        RestaurantOrder order = new RestaurantOrder();
        order.setStatus(status);
        order.setTotal(new BigDecimal(total));
        return order;
    }
}
