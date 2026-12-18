package com.restaurantelegance.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.json.JSONObject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.restaurantelegance.entity.PaymentAttempt;
import com.restaurantelegance.entity.PaymentTransaction;
import com.restaurantelegance.entity.PaymentWebhookEvent;
import com.restaurantelegance.entity.RestaurantOrder;
import com.restaurantelegance.enums.OrderStatus;
import com.restaurantelegance.enums.PaymentStatus;
import com.restaurantelegance.repository.PaymentAttemptRepository;
import com.restaurantelegance.repository.PaymentTransactionRepository;
import com.restaurantelegance.repository.PaymentWebhookEventRepository;
import com.restaurantelegance.repository.RestaurantOrderRepository;

@Service
public class RazorpayWebhookService {
    private static final String GATEWAY_CODE = "RAZORPAY";
    private static final String EVENT_PROCESSED = "PROCESSED";
    private static final String EVENT_PROCESSING = "PROCESSING";
    private static final String CLASS_EXPECTED = "EXPECTED";
    private static final String CLASS_EXCESS = "EXCESS";
    private static final String CLASS_AMOUNT_MISMATCH = "AMOUNT_MISMATCH";
    private static final String CLASS_UNMATCHED = "UNMATCHED";

    private final PaymentWebhookEventRepository webhookEvents;
    private final PaymentAttemptRepository paymentAttempts;
    private final PaymentTransactionRepository paymentTransactions;
    private final RestaurantOrderRepository orders;

    public RazorpayWebhookService(
            PaymentWebhookEventRepository webhookEvents,
            PaymentAttemptRepository paymentAttempts,
            PaymentTransactionRepository paymentTransactions,
            RestaurantOrderRepository orders) {
        this.webhookEvents = webhookEvents;
        this.paymentAttempts = paymentAttempts;
        this.paymentTransactions = paymentTransactions;
        this.orders = orders;
    }

    @Transactional
    public ProcessingResult processVerifiedEvent(String eventId, String rawBody) {
        PaymentWebhookEvent event = webhookEvents.findLockedByRazorpayEventId(eventId)
                .orElse(null);
        if (event != null && EVENT_PROCESSED.equals(event.getProcessingStatus())) {
            return ProcessingResult.DUPLICATE;
        }

        JSONObject root = new JSONObject(rawBody);
        String eventType = requiredString(root, "event");
        if (eventType.length() > 100) {
            throw new IllegalArgumentException("Invalid webhook event type");
        }
        if (event == null) {
            event = new PaymentWebhookEvent();
            event.setRazorpayEventId(eventId);
        }
        event.setEventType(eventType);
        event.setProcessingStatus(EVENT_PROCESSING);
        event = webhookEvents.saveAndFlush(event);

        if ("qr_code.credited".equals(eventType)
                || "payment.captured".equals(eventType)) {
            JSONObject payload = requiredObject(root, "payload");
            JSONObject payment = requiredObject(
                    requiredObject(payload, "payment"),
                    "entity");
            if (!"payment".equalsIgnoreCase(requiredString(payment, "entity"))) {
                throw new IllegalArgumentException("Invalid payment entity");
            }
            String paymentId = requiredString(payment, "id");
            if (paymentId.length() > 100) {
                throw new IllegalArgumentException("Invalid payment identity");
            }

            long amountPaise = requiredPositiveLong(payment, "amount");
            String currency = requiredString(payment, "currency");
            if (currency.length() != 3 || !currency.equals(currency.toUpperCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Invalid payment currency");
            }
            String gatewayStatus = requiredString(payment, "status");
            if (gatewayStatus.length() > 30) {
                throw new IllegalArgumentException("Invalid payment status");
            }
            String paymentMethod = optionalString(payment, "method");
            if (paymentMethod != null && paymentMethod.length() > 30) {
                throw new IllegalArgumentException("Invalid payment method");
            }

            boolean captured = "captured".equalsIgnoreCase(gatewayStatus)
                    && Boolean.TRUE.equals(payment.opt("captured"));
            // Razorpay's documented payment webhook payloads expose the event timestamp here.
            Instant captureEventTime = captured
                    ? Instant.ofEpochSecond(requiredPositiveLong(root, "created_at"))
                    : null;
            String qrCodeId = null;
            String razorpayOrderId = nullableString(payment, "order_id");
            if ("qr_code.credited".equals(eventType)) {
                JSONObject qrCode = requiredObject(
                        requiredObject(payload, "qr_code"),
                        "entity");
                if (!"qr_code".equalsIgnoreCase(requiredString(qrCode, "entity"))) {
                    throw new IllegalArgumentException("Invalid QR code entity");
                }
                qrCodeId = requiredString(qrCode, "id");
                if (qrCodeId.length() > 100) {
                    throw new IllegalArgumentException("Invalid QR code identity");
                }
            }
            if (razorpayOrderId != null && razorpayOrderId.length() > 100) {
                throw new IllegalArgumentException("Invalid Razorpay order identity");
            }

            PaymentTransaction transaction = recordPayment(
                    paymentId,
                    amountPaise,
                    currency,
                    paymentMethod,
                    gatewayStatus,
                    captured,
                    captureEventTime,
                    qrCodeId,
                    razorpayOrderId);
            event.setPaymentTransactionId(transaction.getId());
        }

        event.setProcessingStatus(EVENT_PROCESSED);
        event.setProcessedAt(Instant.now());
        webhookEvents.save(event);
        return ProcessingResult.PROCESSED;
    }

    @Transactional(readOnly = true)
    public boolean eventProcessed(String eventId) {
        return webhookEvents.findByRazorpayEventId(eventId)
                .map(existing -> EVENT_PROCESSED.equals(existing.getProcessingStatus()))
                .orElse(false);
    }

    private PaymentTransaction recordPayment(
            String paymentId,
            long amountPaise,
            String currency,
            String paymentMethod,
            String gatewayStatus,
            boolean captured,
            Instant captureEventTime,
            String qrCodeId,
            String razorpayOrderId) {
        PaymentTransaction existingSnapshot = paymentTransactions
                .findByGatewayCodeAndGatewayPaymentId(GATEWAY_CODE, paymentId)
                .orElse(null);

        PaymentMatch match = resolvePaymentMatch(qrCodeId, razorpayOrderId);
        if (match == null && existingSnapshot != null && existingSnapshot.getOrderId() != null) {
            RestaurantOrder order = orders.findLockedById(existingSnapshot.getOrderId())
                    .orElse(null);
            if (order != null) {
                PaymentAttempt attempt = existingSnapshot.getPaymentAttemptId() == null
                        ? null
                        : paymentAttempts.findLockedById(existingSnapshot.getPaymentAttemptId())
                                .orElse(null);
                match = new PaymentMatch(order, attempt);
            }
        }

        PaymentTransaction transaction = paymentTransactions
                .findLockedByGatewayCodeAndGatewayPaymentId(GATEWAY_CODE, paymentId)
                .orElse(null);
        if (transaction == null) {
            transaction = new PaymentTransaction();
            transaction.setGatewayCode(GATEWAY_CODE);
            transaction.setGatewayPaymentId(paymentId);
        }

        if (match != null) {
            Long orderId = match.order().getId();
            if (transaction.getOrderId() != null
                    && !transaction.getOrderId().equals(orderId)) {
                throw new IllegalStateException(
                        "Payment identity is already associated with a different order");
            }
            if (transaction.getPaymentAttemptId() != null
                    && match.attempt() != null
                    && !transaction.getPaymentAttemptId().equals(match.attempt().getId())) {
                throw new IllegalStateException(
                        "Payment identity is already associated with a different attempt");
            }
            if (transaction.getOrderId() == null) {
                transaction.setOrderId(orderId);
            }
            if (transaction.getPaymentAttemptId() == null && match.attempt() != null) {
                transaction.setPaymentAttemptId(match.attempt().getId());
            }
        }

        Long oldAmount = transaction.getAmountPaise();
        if (oldAmount != null && oldAmount.longValue() != amountPaise) {
            throw new IllegalStateException(
                    "Payment amount conflicts with the existing audit record");
        }
        if (transaction.getCurrency() != null
                && !transaction.getCurrency().equals(currency)) {
            throw new IllegalStateException(
                    "Payment currency conflicts with the existing audit record");
        }
        if (oldAmount == null) {
            transaction.setAmountPaise(amountPaise);
        }
        transaction.setCurrency(currency);
        if (transaction.getPaymentMethod() == null && paymentMethod != null) {
            transaction.setPaymentMethod(paymentMethod);
        }
        updateGatewayStatus(transaction, gatewayStatus);
        if (transaction.getCapturedAt() == null && captured) {
            transaction.setCapturedAt(captureEventTime);
        }

        if (match == null) {
            if (!transaction.isPrimary()) {
                transaction.setClassification(CLASS_UNMATCHED);
            }
        } else {
            updateAttempt(match.attempt(), paymentId, gatewayStatus, captured, captureEventTime, paymentMethod);
            classifyAndPromote(transaction, match, amountPaise, currency, captured);
        }

        PaymentTransaction saved = paymentTransactions.saveAndFlush(transaction);
        if (saved.isPrimary()
                && match != null
                && match.order().getPaymentStatus() == PaymentStatus.PENDING) {
            match.order().setPaymentStatus(PaymentStatus.PAID);
            orders.save(match.order());
        }
        return saved;
    }

    private PaymentMatch resolvePaymentMatch(String qrCodeId, String razorpayOrderId) {
        if (qrCodeId != null) {
            PaymentAttempt snapshot = paymentAttempts.findByRazorpayQrCodeId(qrCodeId)
                    .orElse(null);
            if (snapshot == null || snapshot.getOrder() == null
                    || snapshot.getOrder().getId() == null) {
                return null;
            }
            RestaurantOrder order = orders.findLockedById(snapshot.getOrder().getId())
                    .orElse(null);
            if (order == null) {
                return null;
            }
            PaymentAttempt attempt = paymentAttempts.findLockedByRazorpayQrCodeId(qrCodeId)
                    .orElse(null);
            if (attempt == null || attempt.getOrder() == null
                    || !Objects.equals(attempt.getOrder().getId(), order.getId())) {
                return null;
            }
            return new PaymentMatch(order, attempt);
        }

        if (razorpayOrderId == null) {
            return null;
        }
        List<RestaurantOrder> candidates =
                orders.findAllByRazorpayOrderId(razorpayOrderId);
        if (candidates.size() != 1) {
            return null;
        }
        RestaurantOrder order = orders.findLockedById(candidates.get(0).getId())
                .orElse(null);
        if (order == null) {
            return null;
        }
        List<RestaurantOrder> currentMatches =
                orders.findAllByRazorpayOrderId(razorpayOrderId);
        if (currentMatches.size() != 1
                || !Objects.equals(currentMatches.get(0).getId(), order.getId())
                || !razorpayOrderId.equals(order.getRazorpayOrderId())) {
            return null;
        }
        return new PaymentMatch(order, null);
    }

    private void updateAttempt(
            PaymentAttempt attempt,
            String paymentId,
            String gatewayStatus,
            boolean captured,
            Instant captureEventTime,
            String paymentMethod) {
        if (attempt == null || !captured) {
            return;
        }
        String existingPaymentId = attempt.getRazorpayPaymentId();
        if (existingPaymentId != null && !existingPaymentId.equals(paymentId)) {
            return;
        }
        if (existingPaymentId == null) {
            PaymentAttempt otherAttempt = paymentAttempts.findByRazorpayPaymentId(paymentId)
                    .orElse(null);
            if (otherAttempt != null
                    && !Objects.equals(otherAttempt.getId(), attempt.getId())) {
                throw new IllegalStateException(
                        "Payment identity is already associated with a different attempt");
            }
            attempt.setRazorpayPaymentId(paymentId);
        }
        attempt.setAttemptStatus("PAID");
        attempt.setGatewayPaymentStatus(gatewayStatus);
        if (attempt.getPaymentMethod() == null && paymentMethod != null) {
            attempt.setPaymentMethod(paymentMethod);
        }
        if (attempt.getConfirmedAt() == null) {
            attempt.setConfirmedAt(captureEventTime);
        }
        paymentAttempts.save(attempt);
    }

    private void classifyAndPromote(
            PaymentTransaction transaction,
            PaymentMatch match,
            long amountPaise,
            String currency,
            boolean captured) {
        if (transaction.isPrimary()) {
            return;
        }
        if (!captured) {
            if (transaction.getCapturedAt() == null) {
                transaction.setClassification(CLASS_UNMATCHED);
            }
            return;
        }

        RestaurantOrder order = match.order();
        Long expectedAmount = match.attempt() == null
                ? expectedAmountPaise(order)
                : match.attempt().getAmountPaise();
        String expectedCurrency = match.attempt() == null
                ? "INR"
                : match.attempt().getCurrency();
        if (expectedAmount == null) {
            transaction.setClassification(CLASS_UNMATCHED);
            return;
        }
        if (expectedAmount.longValue() != amountPaise
                || !expectedCurrency.equals(currency)) {
            transaction.setClassification(CLASS_AMOUNT_MISMATCH);
            return;
        }

        boolean anotherPrimary = paymentTransactions
                .findByOrderIdOrderByFirstSeenAtAsc(order.getId())
                .stream()
                .anyMatch(existing -> existing.isPrimary()
                        && !Objects.equals(existing.getId(), transaction.getId()));
        boolean orderCanBePaid = order.getStatus() != OrderStatus.CANCELLED
                && (order.getPaymentStatus() == PaymentStatus.PENDING
                    || order.getPaymentStatus() == PaymentStatus.PAID);
        if (!anotherPrimary && orderCanBePaid) {
            transaction.setClassification(CLASS_EXPECTED);
            transaction.setPrimary(true);
        } else {
            transaction.setClassification(CLASS_EXCESS);
        }
    }

    private Long expectedAmountPaise(RestaurantOrder order) {
        try {
            long amountPaise = order.getTotal().movePointRight(2).longValueExact();
            return amountPaise > 0 ? amountPaise : null;
        } catch (ArithmeticException | NullPointerException exception) {
            return null;
        }
    }

    private void updateGatewayStatus(PaymentTransaction transaction, String gatewayStatus) {
        String current = transaction.getGatewayStatus();
        if (current == null || current.equalsIgnoreCase(gatewayStatus)) {
            transaction.setGatewayStatus(gatewayStatus);
        } else if ("captured".equalsIgnoreCase(gatewayStatus)
                && ("authorized".equalsIgnoreCase(current)
                    || "created".equalsIgnoreCase(current)
                    || "failed".equalsIgnoreCase(current))) {
            transaction.setGatewayStatus(gatewayStatus);
        }
    }

    private JSONObject requiredObject(JSONObject source, String key) {
        Object value = source.opt(key);
        if (value instanceof JSONObject object) {
            return object;
        }
        throw new IllegalArgumentException("Webhook payload is missing " + key);
    }

    private String requiredString(JSONObject source, String key) {
        Object value = source.opt(key);
        if (value instanceof String stringValue && !stringValue.isBlank()) {
            return stringValue;
        }
        throw new IllegalArgumentException("Webhook payload is missing " + key);
    }

    private String nullableString(JSONObject source, String key) {
        Object value = source.opt(key);
        if (value == null || JSONObject.NULL.equals(value)) {
            return null;
        }
        if (value instanceof String stringValue && !stringValue.isBlank()) {
            return stringValue;
        }
        throw new IllegalArgumentException("Webhook payload contains an invalid " + key);
    }

    private String optionalString(JSONObject source, String key) {
        Object value = source.opt(key);
        if (value == null || JSONObject.NULL.equals(value)) {
            return null;
        }
        if (value instanceof String stringValue && !stringValue.isBlank()) {
            return stringValue;
        }
        throw new IllegalArgumentException("Webhook payload contains an invalid " + key);
    }

    private long requiredPositiveLong(JSONObject source, String key) {
        Object value = source.opt(key);
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException("Webhook payload is missing " + key);
        }
        try {
            long result = new BigDecimal(number.toString()).longValueExact();
            if (result <= 0) {
                throw new IllegalArgumentException("Webhook payload contains an invalid " + key);
            }
            return result;
        } catch (NumberFormatException | ArithmeticException exception) {
            throw new IllegalArgumentException("Webhook payload contains an invalid " + key, exception);
        }
    }

    private record PaymentMatch(RestaurantOrder order, PaymentAttempt attempt) {
    }

    public enum ProcessingResult {
        PROCESSED,
        DUPLICATE
    }
}
