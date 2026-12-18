
package com.restaurantelegance.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.json.JSONObject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.razorpay.QrCode;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import com.restaurantelegance.config.RazorpayConfig;
import com.restaurantelegance.dto.OrderResponse;
import com.restaurantelegance.dto.PaymentVerificationRequest;
import com.restaurantelegance.dto.QrPaymentResponse;
import com.restaurantelegance.entity.OrderItem;
import com.restaurantelegance.entity.PaymentAttempt;
import com.restaurantelegance.entity.RestaurantOrder;
import com.restaurantelegance.enums.OrderStatus;
import com.restaurantelegance.enums.PaymentStatus;
import com.restaurantelegance.repository.PaymentAttemptRepository;
import com.restaurantelegance.repository.RestaurantOrderRepository;

@Service
public class PaymentService {

    private static final Duration QR_CODE_LIFETIME = Duration.ofMinutes(30);
    private static final String QR_ATTEMPT_ACTIVE = "ACTIVE";
    private static final String QR_ATTEMPT_CREATING = "CREATING";
    private static final String QR_ATTEMPT_CLOSED = "CLOSED";
    private static final String QR_ATTEMPT_EXPIRED = "EXPIRED";
    private static final String QR_ATTEMPT_FAILED = "FAILED";
    private static final String QR_ATTEMPT_PAID = "PAID";
    private static final String QR_ATTEMPT_UNKNOWN = "UNKNOWN";

    private final RazorpayConfig config;
    private final RestaurantOrderRepository orders;
    private final PaymentAttemptRepository paymentAttempts;
    private final OrderService orderService;
    private final CartService cart;
    private final TransactionTemplate transactions;

    public PaymentService(
            RazorpayConfig config,
            RestaurantOrderRepository orders,
            PaymentAttemptRepository paymentAttempts,
            OrderService orderService,
            CartService cart,
            PlatformTransactionManager transactionManager) {

        this.config = config;
        this.orders = orders;
        this.paymentAttempts = paymentAttempts;
        this.orderService = orderService;
        this.cart = cart;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    @Transactional
    public Map<String, Object> createOrder(Long id, String email)
            throws RazorpayException {

        RestaurantOrder order = orderService.findForUserForUpdate(id, email);

        if (order.getPaymentStatus() == PaymentStatus.COD
                || order.getPaymentStatus() == PaymentStatus.PAID) {

            throw new IllegalArgumentException(
                    "This order does not require online payment");
        }

        if (hasUnresolvedQrAttempt(paymentAttempts.findByOrder_Id(order.getId()))) {
            throw new IllegalStateException(
                    "A QR payment attempt must be resolved before starting Checkout");
        }

        if (config.getKeyId() == null || config.getKeyId().isBlank()
                || config.getKeySecret() == null || config.getKeySecret().isBlank()) {

            throw new IllegalStateException(
                    "Razorpay is not configured. Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET.");
        }

        JSONObject options = new JSONObject();

        options.put(
                "amount",
                order.getTotal()
                        .multiply(java.math.BigDecimal.valueOf(100))
                        .setScale(0, RoundingMode.HALF_UP)
                        .longValueExact()
        );

        options.put("currency", "INR");
        options.put("receipt", "order_" + order.getId());

        // Reuse the existing Razorpay order during payment retry.
        // Create a new Razorpay order only if no gateway order exists.
        if (order.getRazorpayOrderId() == null
                || order.getRazorpayOrderId().isBlank()) {

            com.razorpay.Order gatewayOrder =
                    new RazorpayClient(
                            config.getKeyId(),
                            config.getKeySecret()
                    ).orders.create(options);

            order.setRazorpayOrderId(gatewayOrder.get("id"));

            orders.save(order);
        }

        return Map.of(
                "keyId", config.getKeyId(),
                "razorpayOrderId", order.getRazorpayOrderId(),
                "amount", options.getLong("amount"),
                "currency", options.getString("currency"),
                "restaurantOrderId", order.getId()
        );
    }

    public QrPaymentResponse createQr(Long orderId, String email)
            throws RazorpayException {

        QrReservation reservation = transactions.execute(transactionStatus -> {
            RestaurantOrder order = orderService.findForUserForUpdate(orderId, email);

            if (order.getPaymentStatus() == PaymentStatus.COD) {
                throw new IllegalArgumentException(
                        "This order does not require online payment");
            }

            if (order.getPaymentStatus() != PaymentStatus.PENDING
                    || order.getStatus() != OrderStatus.PLACED) {
                throw new IllegalArgumentException(
                        "This order is not awaiting initial online payment");
            }

            if (order.getRazorpayOrderId() != null
                    && !order.getRazorpayOrderId().isBlank()) {
                throw new IllegalStateException(
                        "A Razorpay Checkout order already exists for this order");
            }

            long amountPaise = toPositivePaise(order.getTotal());

            if (config.getKeyId() == null || config.getKeyId().isBlank()
                    || config.getKeySecret() == null || config.getKeySecret().isBlank()) {
                throw new IllegalStateException(
                        "Razorpay is not configured. Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET.");
            }

            Instant now = Instant.now();
            List<PaymentAttempt> existingAttempts =
                    paymentAttempts.findByOrder_Id(order.getId());

            PaymentAttempt activeQr = findReusableActiveQr(existingAttempts, now);
            if (activeQr != null) {
                return new QrReservation(
                        order.getId(),
                        activeQr.getId(),
                        activeQr.getRazorpayQrCodeId(),
                        amountPaise,
                        activeQr.getQrExpiresAt());
            }

            Instant requestedExpiry =
                    Instant.ofEpochSecond(Instant.now().plus(QR_CODE_LIFETIME).getEpochSecond());
            PaymentAttempt attempt = new PaymentAttempt();
            attempt.setOrder(order);
            attempt.setAttemptStatus(QR_ATTEMPT_CREATING);
            attempt.setAmountPaise(amountPaise);
            attempt.setCurrency("INR");
            attempt.setQrExpiresAt(requestedExpiry);
            paymentAttempts.saveAndFlush(attempt);

            return new QrReservation(
                    order.getId(),
                    attempt.getId(),
                    null,
                    amountPaise,
                    requestedExpiry);
        });

        if (reservation == null) {
            throw new IllegalStateException("Unable to reserve a QR payment attempt");
        }

        if (reservation.existingQrCodeId() != null) {
            return reuseActiveQr(reservation);
        }

        QrPaymentResponse qrResponse;
        try {
            JSONObject options = new JSONObject();
            options.put("type", "upi_qr");
            options.put("usage", "single_use");
            options.put("fixed_amount", true);
            options.put("payment_amount", reservation.amountPaise());
            options.put("close_by", reservation.expiresAt().getEpochSecond());

            QrCode qrCode = new RazorpayClient(
                    config.getKeyId(),
                    config.getKeySecret()
            ).qrCode.create(options);

            qrResponse = toQrResponse(
                    reservation.orderId(),
                    null,
                    qrCode,
                    reservation.amountPaise());
        } catch (Exception exception) {
            try {
                transactions.executeWithoutResult(transactionStatus -> {
                    PaymentAttempt attempt = paymentAttempts.findById(reservation.attemptId())
                            .orElseThrow(() -> new IllegalStateException(
                                    "QR attempt reservation disappeared"));
                    attempt.setAttemptStatus(QR_ATTEMPT_UNKNOWN);
                    paymentAttempts.save(attempt);
                });
            } catch (RuntimeException persistenceException) {
                exception.addSuppressed(persistenceException);
            }

            if (exception instanceof RazorpayException razorpayException) {
                throw razorpayException;
            }

            throw new RazorpayException(
                    "QR creation outcome is uncertain; reconcile before retrying",
                    exception);
        }

        transactions.executeWithoutResult(transactionStatus -> {
            PaymentAttempt attempt = paymentAttempts.findById(reservation.attemptId())
                    .orElseThrow(() -> new IllegalStateException(
                            "QR attempt reservation disappeared"));
            attempt.setRazorpayQrCodeId(qrResponse.qrCodeId());
            attempt.setQrExpiresAt(qrResponse.expiresAt());
            attempt.setAttemptStatus(QR_ATTEMPT_ACTIVE);
            paymentAttempts.save(attempt);
        });

        return qrResponse;
    }

    @Transactional
    public OrderResponse verify(
            String email,
            PaymentVerificationRequest request) throws RazorpayException {

        RestaurantOrder order =
                orderService.findForUserForUpdate(request.orderId(), email);

        if (!Objects.equals(request.razorpayOrderId(), order.getRazorpayOrderId())) {

            throw new IllegalArgumentException(
                    "Payment does not match this order");
        }

        if (config.getKeyId() == null || config.getKeyId().isBlank()
                || config.getKeySecret() == null || config.getKeySecret().isBlank()) {
            throw new IllegalStateException(
                    "Razorpay is not configured. Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET.");
        }

        JSONObject attributes = new JSONObject();

        attributes.put(
                "razorpay_payment_id",
                request.razorpayPaymentId()
        );

        attributes.put(
                "razorpay_order_id",
                request.razorpayOrderId()
        );

        attributes.put(
                "razorpay_signature",
                request.razorpaySignature()
        );

        // Verify the Razorpay payment signature.
        if (!Utils.verifyPaymentSignature(
                attributes,
                config.getKeySecret()
        )) {
            throw new IllegalArgumentException("Invalid payment signature");
        }

        PaymentSnapshot payment = fetchPaymentSnapshot(request.razorpayPaymentId());
        if (payment == null) {
            throw new IllegalStateException("Razorpay did not return payment details");
        }
        String paymentId = requiredPaymentString(payment.id(), "id");
        String gatewayOrderId = requiredPaymentString(payment.orderId(), "order_id");
        String currency = requiredPaymentString(payment.currency(), "currency");
        String gatewayStatus = requiredPaymentString(payment.status(), "status");
        long amountPaise = requiredPaymentAmount(payment.amount());

        if (!request.razorpayPaymentId().equals(paymentId)) {
            throw new IllegalArgumentException(
                    "Razorpay payment identity does not match the verification request");
        }
        if (!Objects.equals(order.getRazorpayOrderId(), gatewayOrderId)) {
            throw new IllegalArgumentException(
                    "Razorpay payment does not belong to this order");
        }
        if (!Boolean.TRUE.equals(payment.captured())
                || !"captured".equalsIgnoreCase(gatewayStatus)) {
            throw new IllegalArgumentException(
                    "Razorpay payment has not been captured");
        }
        if (amountPaise != toPositivePaise(order.getTotal())) {
            throw new IllegalArgumentException(
                    "Razorpay payment amount does not match the order total");
        }
        if (!"INR".equals(currency)) {
            throw new IllegalArgumentException(
                    "Razorpay payment currency does not match the expected currency");
        }

        // Avoid reprocessing an already paid order after revalidating its gateway state.
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            return orderService.toResponse(order);
        }

        if (order.getPaymentStatus() != PaymentStatus.PENDING) {

            throw new IllegalArgumentException(
                    "This order is not awaiting online payment");
        }

        // Mark the order as paid only after signature verification.
        order.setPaymentStatus(PaymentStatus.PAID);

        RestaurantOrder saved = orders.save(order);

        // Collect only the dish IDs belonging to this order.
        List<Long> purchasedDishIds = order.getItems()
                .stream()
                .map(OrderItem::getDishId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();

        // Remove only purchased dishes from this user's cart.
        cart.clearPurchasedItems(
                order.getUser().getId(),
                purchasedDishIds
        );

        return orderService.toResponse(saved);
    }

    protected PaymentSnapshot fetchPaymentSnapshot(String paymentId)
            throws RazorpayException {
        com.razorpay.Payment payment = new RazorpayClient(
                config.getKeyId(),
                config.getKeySecret()
        ).payments.fetch(paymentId);
        if (payment == null) {
            throw new IllegalStateException("Razorpay did not return payment details");
        }
        return new PaymentSnapshot(
                payment.get("id"),
                payment.get("order_id"),
                payment.get("amount"),
                payment.get("currency"),
                payment.get("status"),
                payment.get("captured"));
    }

    private String requiredPaymentString(Object value, String field) {
        if (value instanceof String stringValue && !stringValue.isBlank()) {
            return stringValue;
        }
        throw new IllegalArgumentException(
                "Razorpay payment is missing " + field);
    }

    private long requiredPaymentAmount(Object value) {
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException(
                    "Razorpay payment is missing amount");
        }
        try {
            long amountPaise = new BigDecimal(number.toString()).longValueExact();
            if (amountPaise <= 0) {
                throw new IllegalArgumentException(
                        "Razorpay payment amount must be greater than zero");
            }
            return amountPaise;
        } catch (NumberFormatException | ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "Razorpay payment amount is invalid",
                    exception);
        }
    }

    private QrPaymentResponse reuseActiveQr(QrReservation reservation)
            throws RazorpayException {

        QrCode qrCode = new RazorpayClient(
                config.getKeyId(),
                config.getKeySecret()
        ).qrCode.fetch(reservation.existingQrCodeId());

        String qrStatus = requiredString(qrCode, "status");
        if (!"active".equalsIgnoreCase(qrStatus)) {
            throw new IllegalStateException(
                    "The existing QR is no longer active; reconcile its payment before retrying");
        }

        QrPaymentResponse response =
                toQrResponse(
                        reservation.orderId(),
                        reservation.existingQrCodeId(),
                        qrCode,
                        reservation.amountPaise());
        transactions.executeWithoutResult(transactionStatus -> {
            PaymentAttempt attempt = paymentAttempts.findById(reservation.attemptId())
                    .orElseThrow(() -> new IllegalStateException(
                            "QR attempt reservation disappeared"));
            attempt.setQrExpiresAt(response.expiresAt());
            paymentAttempts.save(attempt);
        });
        return response;
    }

    private PaymentAttempt findReusableActiveQr(
            List<PaymentAttempt> attempts,
            Instant now) {

        PaymentAttempt activeQr = null;
        for (PaymentAttempt attempt : attempts) {
            String status = attempt.getAttemptStatus();

            if (QR_ATTEMPT_FAILED.equals(status)
                    || QR_ATTEMPT_CLOSED.equals(status)) {
                continue;
            }

            if (!QR_ATTEMPT_ACTIVE.equals(status)) {
                throw new IllegalStateException(
                        "A previous QR payment attempt needs reconciliation before another QR can be created");
            }

            if (activeQr != null) {
                throw new IllegalStateException(
                        "Multiple active QR attempts require reconciliation");
            }

            if (attempt.getQrExpiresAt() == null
                    || !attempt.getQrExpiresAt().isAfter(now)
                    || attempt.getRazorpayQrCodeId() == null
                    || attempt.getRazorpayQrCodeId().isBlank()) {
                throw new IllegalStateException(
                        "A previous QR payment attempt needs reconciliation before another QR can be created");
            }

            activeQr = attempt;
        }

        return activeQr;
    }

    private boolean hasUnresolvedQrAttempt(List<PaymentAttempt> attempts) {
        return attempts.stream()
                .anyMatch(attempt -> !isResolvedQrAttempt(attempt.getAttemptStatus()));
    }

    private boolean isResolvedQrAttempt(String status) {
        return QR_ATTEMPT_FAILED.equals(status)
                || QR_ATTEMPT_EXPIRED.equals(status)
                || QR_ATTEMPT_CLOSED.equals(status);
    }

    private QrPaymentResponse toQrResponse(
            Long orderId,
            String existingQrCodeId,
            QrCode qrCode,
            long expectedAmountPaise) {

        String qrCodeId = requiredString(qrCode, "id");
        String imageUrl = requiredString(qrCode, "image_url");
        String status = requiredString(qrCode, "status");
        if (!"active".equalsIgnoreCase(status)) {
            throw new IllegalStateException(
                    "Razorpay did not return an active QR code");
        }

        long responseAmountPaise = requiredLong(qrCode, "payment_amount");
        if (responseAmountPaise != expectedAmountPaise) {
            throw new IllegalStateException(
                    "Razorpay QR amount does not match the order total");
        }

        Instant expiresAt = Instant.ofEpochSecond(requiredLong(qrCode, "close_by"));
        if (!expiresAt.isAfter(Instant.now())) {
            throw new IllegalStateException(
                    "Razorpay returned an expired QR code");
        }

        if (existingQrCodeId != null && !existingQrCodeId.equals(qrCodeId)) {
            throw new IllegalStateException(
                    "Razorpay returned a different QR code than the saved attempt");
        }

        return new QrPaymentResponse(
                orderId,
                qrCodeId,
                imageUrl,
                BigDecimal.valueOf(responseAmountPaise, 2),
                "INR",
                expiresAt,
                QR_ATTEMPT_ACTIVE);
    }

    private long toPositivePaise(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Order amount must be greater than zero");
        }

        try {
            return amount.movePointRight(2).longValueExact();
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "Order amount must have no more than two decimal places",
                    exception);
        }
    }

    private String requiredString(QrCode qrCode, String field) {
        Object value = qrCode.get(field);
        if (!(value instanceof String stringValue) || stringValue.isBlank()) {
            throw new IllegalStateException(
                    "Razorpay QR response is missing " + field);
        }
        return stringValue;
    }

    private long requiredLong(QrCode qrCode, String field) {
        Object value = qrCode.get(field);
        if (!(value instanceof Number number)) {
            throw new IllegalStateException(
                    "Razorpay QR response is missing " + field);
        }

        try {
            return new BigDecimal(number.toString()).longValueExact();
        } catch (NumberFormatException | ArithmeticException exception) {
            throw new IllegalStateException(
                    "Razorpay QR response contains an invalid " + field,
                    exception);
        }
    }

    private record QrReservation(
            Long orderId,
            Long attemptId,
            String existingQrCodeId,
            long amountPaise,
            Instant expiresAt) {
    }

    protected record PaymentSnapshot(
            Object id,
            Object orderId,
            Object amount,
            Object currency,
            Object status,
            Object captured) {
    }
}
