
package com.restaurantelegance.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.restaurantelegance.dto.OrderItemResponse;
import com.restaurantelegance.dto.OrderResponse;
import com.restaurantelegance.entity.CartItem;
import com.restaurantelegance.entity.OrderItem;
import com.restaurantelegance.entity.RestaurantOrder;
import com.restaurantelegance.entity.User;
import com.restaurantelegance.enums.OrderStatus;
import com.restaurantelegance.enums.PaymentStatus;
import com.restaurantelegance.exception.ResourceNotFoundException;
import com.restaurantelegance.repository.RestaurantOrderRepository;
import com.restaurantelegance.repository.UserRepository;

@Service
public class OrderService {

    private final RestaurantOrderRepository orders;
    private final UserRepository users;
    private final CartService cart;
    private final SimpMessagingTemplate messaging;

    public OrderService(
            RestaurantOrderRepository orders,
            UserRepository users,
            CartService cart,
            SimpMessagingTemplate messaging) {

        this.orders = orders;
        this.users = users;
        this.cart = cart;
        this.messaging = messaging;
    }

    @Transactional
    public OrderResponse place(String email, boolean cashOnDelivery) {

        User user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<CartItem> cartItems = cart.items(user.getId());

        if (cartItems.isEmpty()) {
            throw new IllegalArgumentException("Cart is empty");
        }

        BigDecimal total = BigDecimal.ZERO;

        // Validate dishes and calculate the current cart total.
        for (CartItem cartItem : cartItems) {

            if (!cartItem.getDish().isAvailable()) {
                throw new IllegalArgumentException(
                        cartItem.getDish().getName() + " is no longer available");
            }

            total = total.add(
                    cartItem.getDish().getPrice()
                            .multiply(BigDecimal.valueOf(cartItem.getQuantity())));
        }

        // For Razorpay, search for an existing matching pending order.
        if (!cashOnDelivery) {

            List<RestaurantOrder> pendingOrders =
                    orders.findByUserIdAndPaymentStatusOrderByCreatedAtDesc(
                            user.getId(), PaymentStatus.PENDING);

            for (RestaurantOrder pendingOrder : pendingOrders) {

                if (pendingOrder.getTotal().compareTo(total) != 0) {
                    continue;
                }

                if (pendingOrder.getItems().size() != cartItems.size()) {
                    continue;
                }

                boolean matches = cartItems.stream().allMatch(cartItem ->
                        pendingOrder.getItems().stream().anyMatch(orderItem ->
                                Objects.equals(
                                        orderItem.getDishId(),
                                        cartItem.getDish().getId())
                                && orderItem.getQuantity() == cartItem.getQuantity()
                                && orderItem.getUnitPrice().compareTo(
                                        cartItem.getDish().getPrice()) == 0
                        )
                );

                if (matches) {
                    return toResponse(pendingOrder);
                }
            }
        }

        // Create a new order if no matching pending order exists.
        RestaurantOrder order = new RestaurantOrder();

        order.setUser(user);
        order.setStatus(OrderStatus.PLACED);
        order.setPaymentStatus(
                cashOnDelivery ? PaymentStatus.COD : PaymentStatus.PENDING);

        for (CartItem cartItem : cartItems) {

            OrderItem item = new OrderItem();

            item.setDishId(cartItem.getDish().getId());
            item.setDishName(cartItem.getDish().getName());
            item.setUnitPrice(cartItem.getDish().getPrice());
            item.setQuantity(cartItem.getQuantity());

            order.addItem(item);
        }

        order.setTotal(total);

        RestaurantOrder saved = orders.save(order);

        // Clear the cart immediately for COD only.
        if (cashOnDelivery) {
            cart.clear(user.getId());
        }

        // Razorpay keeps the cart until successful payment verification.
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> mine(String email) {

        User user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        return orders.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> all() {

        return orders.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public OrderResponse updateStatus(Long id, OrderStatus status) {

        RestaurantOrder order = orders.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        OrderStatus currentStatus = order.getStatus();

        // Validate the next permitted order status.
        boolean validTransition = switch (currentStatus) {

            case PLACED ->
                    status == OrderStatus.CONFIRMED
                    || status == OrderStatus.CANCELLED;

            case CONFIRMED ->
                    status == OrderStatus.PREPARING
                    || status == OrderStatus.CANCELLED;

            case PREPARING ->
                    status == OrderStatus.OUT_FOR_DELIVERY
                    || status == OrderStatus.CANCELLED;

            case OUT_FOR_DELIVERY ->
                    status == OrderStatus.DELIVERED
                    || status == OrderStatus.CANCELLED;

            case DELIVERED, CANCELLED -> false;
        };

        if (!validTransition) {
            throw new IllegalArgumentException(
                    "Invalid order status transition: "
                    + currentStatus + " to " + status);
        }

        order.setStatus(status);

        RestaurantOrder saved = orders.save(order);

        OrderResponse response = toResponse(saved);

        // Notify customers about the updated order status.
        messaging.convertAndSend("/topic/orders/" + id, response);

        return response;
    }

    @Transactional(readOnly = true)
    public RestaurantOrder findForUser(Long id, String email) {

        User user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        return orders.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    @Transactional
    public RestaurantOrder findForUserForUpdate(Long id, String email) {

        User user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        return orders.findByIdAndUserIdForUpdate(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    public OrderResponse toResponse(RestaurantOrder order) {

        List<OrderItemResponse> items = order.getItems()
                .stream()
                .map(item -> new OrderItemResponse(
                        item.getDishName(),
                        item.getUnitPrice(),
                        item.getQuantity()))
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getCreatedAt(),
                order.getStatus(),
                order.getPaymentStatus(),
                order.getTotal(),
                order.getRazorpayOrderId(),
                items);
    }
}
