package com.restaurantelegance.service;

import com.restaurantelegance.dto.FeedbackRequest;
import com.restaurantelegance.dto.FeedbackResponse;
import com.restaurantelegance.entity.Feedback;
import com.restaurantelegance.entity.RestaurantOrder;
import com.restaurantelegance.entity.User;
import com.restaurantelegance.enums.OrderStatus;
import com.restaurantelegance.exception.ResourceNotFoundException;
import com.restaurantelegance.repository.FeedbackRepository;
import com.restaurantelegance.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FeedbackService {
    private final FeedbackRepository feedback;
    private final UserRepository users;
    private final OrderService orders;
    public FeedbackService(FeedbackRepository feedback, UserRepository users, OrderService orders) {
        this.feedback = feedback; this.users = users; this.orders = orders;
    }

    @Transactional
    public FeedbackResponse submit(String email, FeedbackRequest request) {
        User user = users.findByEmailIgnoreCase(email).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        RestaurantOrder order = orders.findForUser(request.orderId(), email);
        if (order.getStatus() != OrderStatus.DELIVERED) throw new IllegalArgumentException("Feedback is available after delivery");
        if (feedback.existsByOrderId(request.orderId())) throw new IllegalArgumentException("Feedback was already submitted for this order");
        Feedback item = new Feedback();
        item.setUser(user); item.setOrderId(request.orderId()); item.setRating(request.rating()); item.setComments(request.comments().trim());
        Feedback saved = feedback.save(item);
        return new FeedbackResponse(saved.getId(), saved.getOrderId(), saved.getRating(), saved.getComments(), saved.getCreatedAt());
    }
}
