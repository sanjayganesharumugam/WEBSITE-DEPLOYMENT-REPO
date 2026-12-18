package com.restaurantelegance.controller;

import com.restaurantelegance.dto.FeedbackRequest;
import com.restaurantelegance.dto.FeedbackResponse;
import com.restaurantelegance.service.FeedbackService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {
    private final FeedbackService feedback;
    public FeedbackController(FeedbackService feedback) { this.feedback = feedback; }
    @PostMapping public FeedbackResponse submit(Authentication auth, @Valid @RequestBody FeedbackRequest request) {
        return feedback.submit(auth.getName(), request);
    }
}
