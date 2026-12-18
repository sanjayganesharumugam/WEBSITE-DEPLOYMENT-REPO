package com.restaurantelegance.controller;

import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import com.restaurantelegance.config.RazorpayConfig;
import com.restaurantelegance.dto.OrderResponse;
import com.restaurantelegance.dto.PaymentVerificationRequest;
import com.restaurantelegance.dto.QrPaymentResponse;
import com.restaurantelegance.service.PaymentService;
import com.restaurantelegance.service.RazorpayWebhookService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final PaymentService payments;
    private final RazorpayWebhookService webhooks;
    private final RazorpayConfig razorpayConfig;

    public PaymentController(
            PaymentService payments,
            RazorpayWebhookService webhooks,
            RazorpayConfig razorpayConfig) {
        this.payments = payments;
        this.webhooks = webhooks;
        this.razorpayConfig = razorpayConfig;
    }

    @PostMapping("/razorpay/order/{orderId}")
    public Map<String, Object> create(Authentication auth, @PathVariable Long orderId) throws RazorpayException {
        return payments.createOrder(orderId, auth.getName());
    }
    @PostMapping("/razorpay/qr/{orderId}")
    public QrPaymentResponse createQr(Authentication auth, @PathVariable Long orderId)
            throws RazorpayException {
        return payments.createQr(orderId, auth.getName());
    }
    @PostMapping("/razorpay/verify")
    public OrderResponse verify(Authentication auth, @Valid @RequestBody PaymentVerificationRequest request)
            throws RazorpayException {
        return payments.verify(auth.getName(), request);
    }

    @PostMapping("/razorpay/webhook")
    public ResponseEntity<Void> webhook(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "x-razorpay-event-id", required = false) String eventId) {
        String webhookSecret = razorpayConfig.getWebhookSecret();
        if (webhookSecret == null || webhookSecret.isBlank()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
        if (signature == null || signature.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        try {
            if (!Utils.verifyWebhookSignature(rawBody, signature, webhookSecret)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
        } catch (RazorpayException | IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        if (eventId == null || eventId.isBlank()
                || eventId.length() > 100
                || !eventId.equals(eventId.trim())) {
            return ResponseEntity.badRequest().build();
        }

        try {
            webhooks.processVerifiedEvent(eventId, rawBody);
        } catch (DataIntegrityViolationException exception) {
            if (webhooks.eventProcessed(eventId)) {
                return ResponseEntity.ok().build();
            }
            throw exception;
        }
        return ResponseEntity.ok().build();
    }
}
