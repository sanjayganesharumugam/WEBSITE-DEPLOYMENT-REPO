package com.restaurantelegance.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.Optional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;

import com.restaurantelegance.config.RazorpayConfig;
import com.restaurantelegance.dto.PaymentVerificationRequest;
import com.restaurantelegance.entity.RestaurantOrder;
import com.restaurantelegance.entity.User;
import com.restaurantelegance.enums.PaymentStatus;
import com.restaurantelegance.repository.PaymentAttemptRepository;
import com.restaurantelegance.repository.RestaurantOrderRepository;
import com.restaurantelegance.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class PaymentServiceVerifyTest {
    private static final Long ORDER_ID = 41L;
    private static final Long USER_ID = 7L;
    private static final String EMAIL = "guest@example.test";
    private static final String PAYMENT_ID = "pay_test_1";
    private static final String GATEWAY_ORDER_ID = "order_test_1";
    private static final String KEY_SECRET = "test-only-secret";

    @Mock
    private RestaurantOrderRepository orders;
    @Mock
    private PaymentAttemptRepository paymentAttempts;
    @Mock
    private UserRepository users;
    @Mock
    private PlatformTransactionManager transactionManager;

    private RestaurantOrder order;
    private PaymentService.PaymentSnapshot validPayment;
    private int fetchCount;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(USER_ID);

        order = new RestaurantOrder();
        order.setId(ORDER_ID);
        order.setUser(user);
        order.setTotal(new BigDecimal("25.99"));
        order.setRazorpayOrderId(GATEWAY_ORDER_ID);
        order.setPaymentStatus(PaymentStatus.PENDING);

        when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));
        when(orders.findByIdAndUserIdForUpdate(ORDER_ID, USER_ID))
                .thenReturn(Optional.of(order));

        validPayment = new PaymentService.PaymentSnapshot(
                PAYMENT_ID,
                GATEWAY_ORDER_ID,
                2599L,
                "INR",
                "captured",
                true);
    }

    @Test
    void marksOrderPaidOnlyAfterValidSignatureAndCapturedPaymentChecks() throws Exception {
        when(orders.save(any(RestaurantOrder.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        PaymentService service = serviceReturning(validPayment);

        var response = service.verify(EMAIL, validRequest());

        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        assertEquals(PaymentStatus.PAID, response.paymentStatus());
        assertEquals(1, fetchCount);
        verify(orders).findByIdAndUserIdForUpdate(ORDER_ID, USER_ID);
        verify(orders).save(order);
    }

    @Test
    void rejectsInvalidSignatureWithoutFetchingOrPayingOrder() {
        PaymentService service = serviceReturning(validPayment);
        PaymentVerificationRequest request = new PaymentVerificationRequest(
                ORDER_ID, PAYMENT_ID, GATEWAY_ORDER_ID, "invalid-signature");

        assertThrows(IllegalArgumentException.class,
                () -> service.verify(EMAIL, request));

        assertOrderRemainsPending();
        assertEquals(0, fetchCount);
        verify(orders, never()).save(any(RestaurantOrder.class));
    }

    @Test
    void rejectsPaymentThatIsNotCaptured() {
        PaymentService.PaymentSnapshot payment = payment(
                PAYMENT_ID, GATEWAY_ORDER_ID, 2599L, "INR", "authorized", false);

        assertRejected(payment);
    }

    @Test
    void rejectsPaymentWithUnexpectedStatusEvenWhenCapturedFlagIsTrue() {
        PaymentService.PaymentSnapshot payment = payment(
                PAYMENT_ID, GATEWAY_ORDER_ID, 2599L, "INR", "authorized", true);

        assertRejected(payment);
    }

    @Test
    void rejectsPaymentWithMismatchedAmount() {
        assertRejected(payment(
                PAYMENT_ID, GATEWAY_ORDER_ID, 2598L, "INR", "captured", true));
    }

    @Test
    void rejectsPaymentWithMismatchedCurrency() {
        assertRejected(payment(
                PAYMENT_ID, GATEWAY_ORDER_ID, 2599L, "USD", "captured", true));
    }

    @Test
    void rejectsPaymentAssociatedWithDifferentGatewayOrder() {
        assertRejected(payment(
                PAYMENT_ID, "order_other", 2599L, "INR", "captured", true));
    }

    @Test
    void rejectsPaymentWithDifferentGatewayPaymentId() {
        assertRejected(payment(
                "pay_other", GATEWAY_ORDER_ID, 2599L, "INR", "captured", true));
    }

    private void assertRejected(PaymentService.PaymentSnapshot payment) {
        PaymentService service = serviceReturning(payment);

        assertThrows(IllegalArgumentException.class,
                () -> service.verify(EMAIL, validRequest()));

        assertOrderRemainsPending();
        verify(orders, never()).save(any(RestaurantOrder.class));
    }

    private void assertOrderRemainsPending() {
        assertEquals(PaymentStatus.PENDING, order.getPaymentStatus());
    }

    private PaymentService serviceReturning(PaymentService.PaymentSnapshot payment) {
        RazorpayConfig config = new RazorpayConfig();
        config.setKeyId("test-key-id");
        config.setKeySecret(KEY_SECRET);

        CartService cart = new CartService(null, null, null);
        OrderService orderService = new OrderService(orders, users, cart, null);

        return new PaymentService(
                config,
                orders,
                paymentAttempts,
                orderService,
                cart,
                transactionManager) {
            @Override
            protected PaymentSnapshot fetchPaymentSnapshot(String paymentId) {
                fetchCount++;
                return payment;
            }
        };
    }

    private PaymentVerificationRequest validRequest() {
        String signature = signatureFor(GATEWAY_ORDER_ID, PAYMENT_ID);
        return new PaymentVerificationRequest(
                ORDER_ID, PAYMENT_ID, GATEWAY_ORDER_ID, signature);
    }

    private PaymentService.PaymentSnapshot payment(
            Object paymentId,
            Object orderId,
            Object amount,
            Object currency,
            Object status,
            Object captured) {
        return new PaymentService.PaymentSnapshot(
                paymentId, orderId, amount, currency, status, captured);
    }

    private String signatureFor(String orderId, String paymentId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    KEY_SECRET.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"));
            byte[] digest = mac.doFinal(
                    (orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException exception) {
            throw new AssertionError("Unable to create test signature", exception);
        }
    }
}
