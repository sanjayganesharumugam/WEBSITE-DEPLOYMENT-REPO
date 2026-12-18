package com.restaurantelegance.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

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

@ExtendWith(MockitoExtension.class)
class RazorpayWebhookServiceTest {
    private static final Long ORDER_ID = 41L;
    private static final Long ATTEMPT_ID = 61L;
    private static final long AMOUNT_PAISE = 2599L;
    private static final long EVENT_TIME_SECONDS = 1_700_000_000L;

    @Mock
    private PaymentWebhookEventRepository webhookEvents;
    @Mock
    private PaymentAttemptRepository paymentAttempts;
    @Mock
    private PaymentTransactionRepository paymentTransactions;
    @Mock
    private RestaurantOrderRepository orders;

    private RazorpayWebhookService webhooks;

    @BeforeEach
    void setUp() {
        webhooks = new RazorpayWebhookService(
                webhookEvents,
                paymentAttempts,
                paymentTransactions,
                orders);
    }

    private void stubEventPersistence() {
        when(webhookEvents.saveAndFlush(any(PaymentWebhookEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(webhookEvents.save(any(PaymentWebhookEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void qrCodeCreditedMatchesByQrIdAndMakesOnlyCapturedExpectedPaymentPrimary() {
        stubEventPersistence();
        RestaurantOrder order = order(PaymentStatus.PENDING);
        PaymentAttempt attempt = attempt(order, null);
        when(webhookEvents.findLockedByRazorpayEventId("evt_qr"))
                .thenReturn(Optional.empty());
        when(paymentAttempts.findByRazorpayQrCodeId("qr_local"))
                .thenReturn(Optional.of(attempt));
        when(orders.findLockedById(ORDER_ID)).thenReturn(Optional.of(order));
        when(paymentAttempts.findLockedByRazorpayQrCodeId("qr_local"))
                .thenReturn(Optional.of(attempt));
        when(paymentTransactions.findByGatewayCodeAndGatewayPaymentId(
                "RAZORPAY", "pay_first"))
                .thenReturn(Optional.empty());
        when(paymentTransactions.findLockedByGatewayCodeAndGatewayPaymentId(
                "RAZORPAY", "pay_first"))
                .thenReturn(Optional.empty());
        when(paymentTransactions.findByOrderIdOrderByFirstSeenAtAsc(ORDER_ID))
                .thenReturn(List.of());
        when(paymentTransactions.saveAndFlush(any(PaymentTransaction.class)))
                .thenAnswer(invocation -> {
                    PaymentTransaction transaction = invocation.getArgument(0);
                    ReflectionTestUtils.setField(transaction, "id", 801L);
                    return transaction;
                });

        webhooks.processVerifiedEvent("evt_qr", qrPayload("pay_first"));

        ArgumentCaptor<PaymentTransaction> transactionCaptor =
                ArgumentCaptor.forClass(PaymentTransaction.class);
        verify(paymentTransactions).saveAndFlush(transactionCaptor.capture());
        PaymentTransaction transaction = transactionCaptor.getValue();
        assertEquals(ORDER_ID, transaction.getOrderId());
        assertEquals(ATTEMPT_ID, transaction.getPaymentAttemptId());
        assertEquals(AMOUNT_PAISE, transaction.getAmountPaise());
        assertEquals("INR", transaction.getCurrency());
        assertEquals("EXPECTED", transaction.getClassification());
        assertTrue(transaction.isPrimary());
        assertEquals(Instant.ofEpochSecond(EVENT_TIME_SECONDS), transaction.getCapturedAt());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        assertEquals("pay_first", attempt.getRazorpayPaymentId());
    }

    @Test
    void secondDistinctCapturedPaymentIsStoredAsExcessWithoutReplacingPrimary() {
        stubEventPersistence();
        RestaurantOrder order = order(PaymentStatus.PAID);
        PaymentAttempt attempt = attempt(order, "pay_first");
        PaymentTransaction primary = transaction(
                801L, ORDER_ID, ATTEMPT_ID, "pay_first", true, "EXPECTED");
        when(webhookEvents.findLockedByRazorpayEventId("evt_second"))
                .thenReturn(Optional.empty());
        when(paymentAttempts.findByRazorpayQrCodeId("qr_local"))
                .thenReturn(Optional.of(attempt));
        when(orders.findLockedById(ORDER_ID)).thenReturn(Optional.of(order));
        when(paymentAttempts.findLockedByRazorpayQrCodeId("qr_local"))
                .thenReturn(Optional.of(attempt));
        when(paymentTransactions.findByGatewayCodeAndGatewayPaymentId(
                "RAZORPAY", "pay_second"))
                .thenReturn(Optional.empty());
        when(paymentTransactions.findLockedByGatewayCodeAndGatewayPaymentId(
                "RAZORPAY", "pay_second"))
                .thenReturn(Optional.empty());
        when(paymentTransactions.findByOrderIdOrderByFirstSeenAtAsc(ORDER_ID))
                .thenReturn(List.of(primary));
        when(paymentTransactions.saveAndFlush(any(PaymentTransaction.class)))
                .thenAnswer(invocation -> {
                    PaymentTransaction transaction = invocation.getArgument(0);
                    ReflectionTestUtils.setField(transaction, "id", 802L);
                    return transaction;
                });

        webhooks.processVerifiedEvent("evt_second", qrPayload("pay_second"));

        ArgumentCaptor<PaymentTransaction> transactionCaptor =
                ArgumentCaptor.forClass(PaymentTransaction.class);
        verify(paymentTransactions).saveAndFlush(transactionCaptor.capture());
        PaymentTransaction excess = transactionCaptor.getValue();
        assertEquals("EXCESS", excess.getClassification());
        assertFalse(excess.isPrimary());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        assertEquals("pay_first", attempt.getRazorpayPaymentId());
    }

    @Test
    void checkoutPaymentUsesRazorpayOrderIdAndRequiresCapturedAmountAndCurrency() {
        stubEventPersistence();
        RestaurantOrder order = order(PaymentStatus.PENDING);
        when(webhookEvents.findLockedByRazorpayEventId("evt_checkout"))
                .thenReturn(Optional.empty());
        when(orders.findAllByRazorpayOrderId("order_remote"))
                .thenReturn(List.of(order));
        when(orders.findLockedById(ORDER_ID)).thenReturn(Optional.of(order));
        when(paymentTransactions.findByGatewayCodeAndGatewayPaymentId(
                "RAZORPAY", "pay_checkout"))
                .thenReturn(Optional.empty());
        when(paymentTransactions.findLockedByGatewayCodeAndGatewayPaymentId(
                "RAZORPAY", "pay_checkout"))
                .thenReturn(Optional.empty());
        when(paymentTransactions.findByOrderIdOrderByFirstSeenAtAsc(ORDER_ID))
                .thenReturn(List.of());
        when(paymentTransactions.saveAndFlush(any(PaymentTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        webhooks.processVerifiedEvent(
                "evt_checkout",
                checkoutPayload("pay_checkout", AMOUNT_PAISE, "INR", "captured", true));

        ArgumentCaptor<PaymentTransaction> transactionCaptor =
                ArgumentCaptor.forClass(PaymentTransaction.class);
        verify(paymentTransactions).saveAndFlush(transactionCaptor.capture());
        assertTrue(transactionCaptor.getValue().isPrimary());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
    }

    @Test
    void amountMismatchIsAuditedButDoesNotMakeOrderPaid() {
        stubEventPersistence();
        RestaurantOrder order = order(PaymentStatus.PENDING);
        when(webhookEvents.findLockedByRazorpayEventId("evt_mismatch"))
                .thenReturn(Optional.empty());
        when(orders.findAllByRazorpayOrderId("order_remote"))
                .thenReturn(List.of(order));
        when(orders.findLockedById(ORDER_ID)).thenReturn(Optional.of(order));
        when(paymentTransactions.findByGatewayCodeAndGatewayPaymentId(
                "RAZORPAY", "pay_mismatch"))
                .thenReturn(Optional.empty());
        when(paymentTransactions.findLockedByGatewayCodeAndGatewayPaymentId(
                "RAZORPAY", "pay_mismatch"))
                .thenReturn(Optional.empty());
        when(paymentTransactions.saveAndFlush(any(PaymentTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        webhooks.processVerifiedEvent(
                "evt_mismatch",
                checkoutPayload("pay_mismatch", AMOUNT_PAISE + 1, "INR", "captured", true));

        ArgumentCaptor<PaymentTransaction> transactionCaptor =
                ArgumentCaptor.forClass(PaymentTransaction.class);
        verify(paymentTransactions).saveAndFlush(transactionCaptor.capture());
        assertEquals("AMOUNT_MISMATCH", transactionCaptor.getValue().getClassification());
        assertFalse(transactionCaptor.getValue().isPrimary());
        assertEquals(PaymentStatus.PENDING, order.getPaymentStatus());
        verify(orders, never()).save(order);
    }

    @Test
    void duplicateProcessedEventIsNotParsedOrProcessedAgain() {
        PaymentWebhookEvent existing = new PaymentWebhookEvent();
        existing.setRazorpayEventId("evt_done");
        existing.setEventType("payment.captured");
        existing.setProcessingStatus("PROCESSED");
        when(webhookEvents.findLockedByRazorpayEventId("evt_done"))
                .thenReturn(Optional.of(existing));

        assertEquals(
                RazorpayWebhookService.ProcessingResult.DUPLICATE,
                webhooks.processVerifiedEvent("evt_done", "not-json"));
        verify(paymentTransactions, never()).saveAndFlush(any(PaymentTransaction.class));
    }

    private RestaurantOrder order(PaymentStatus paymentStatus) {
        RestaurantOrder order = new RestaurantOrder();
        order.setId(ORDER_ID);
        order.setTotal(new BigDecimal("25.99"));
        order.setStatus(OrderStatus.PLACED);
        order.setPaymentStatus(paymentStatus);
        order.setRazorpayOrderId("order_remote");
        return order;
    }

    private PaymentAttempt attempt(RestaurantOrder order, String paymentId) {
        PaymentAttempt attempt = new PaymentAttempt();
        ReflectionTestUtils.setField(attempt, "id", ATTEMPT_ID);
        attempt.setOrder(order);
        attempt.setRazorpayQrCodeId("qr_local");
        attempt.setAttemptStatus("ACTIVE");
        attempt.setAmountPaise(AMOUNT_PAISE);
        attempt.setCurrency("INR");
        attempt.setQrExpiresAt(Instant.ofEpochSecond(EVENT_TIME_SECONDS + 1000));
        attempt.setRazorpayPaymentId(paymentId);
        return attempt;
    }

    private PaymentTransaction transaction(
            Long id,
            Long orderId,
            Long attemptId,
            String paymentId,
            boolean primary,
            String classification) {
        PaymentTransaction transaction = new PaymentTransaction();
        ReflectionTestUtils.setField(transaction, "id", id);
        transaction.setGatewayCode("RAZORPAY");
        transaction.setGatewayPaymentId(paymentId);
        transaction.setOrderId(orderId);
        transaction.setPaymentAttemptId(attemptId);
        transaction.setAmountPaise(AMOUNT_PAISE);
        transaction.setCurrency("INR");
        transaction.setGatewayStatus("captured");
        transaction.setCapturedAt(Instant.ofEpochSecond(EVENT_TIME_SECONDS));
        transaction.setClassification(classification);
        transaction.setPrimary(primary);
        return transaction;
    }

    private String qrPayload(String paymentId) {
        return """
                {
                  "event":"qr_code.credited",
                  "created_at":%d,
                  "payload":{
                    "payment":{"entity":{
                      "id":"%s","entity":"payment","amount":%d,"currency":"INR",
                      "status":"captured","captured":true,"order_id":null,"method":"upi"
                    }},
                    "qr_code":{"entity":{"id":"qr_local","entity":"qr_code"}}
                  }
                }
                """.formatted(EVENT_TIME_SECONDS, paymentId, AMOUNT_PAISE);
    }

    private String checkoutPayload(
            String paymentId,
            long amount,
            String currency,
            String status,
            boolean captured) {
        return """
                {
                  "event":"payment.captured",
                  "created_at":%d,
                  "payload":{"payment":{"entity":{
                    "id":"%s","entity":"payment","amount":%d,"currency":"%s",
                    "status":"%s","captured":%s,"order_id":"order_remote","method":"upi"
                  }}}
                }
                """.formatted(EVENT_TIME_SECONDS, paymentId, amount, currency, status, captured);
    }
}
