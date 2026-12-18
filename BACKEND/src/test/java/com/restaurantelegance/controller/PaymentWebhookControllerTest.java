package com.restaurantelegance.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.restaurantelegance.config.RazorpayConfig;
import com.restaurantelegance.entity.PaymentWebhookEvent;
import com.restaurantelegance.repository.PaymentAttemptRepository;
import com.restaurantelegance.repository.PaymentTransactionRepository;
import com.restaurantelegance.repository.PaymentWebhookEventRepository;
import com.restaurantelegance.repository.RestaurantOrderRepository;
import com.restaurantelegance.service.RazorpayWebhookService;

@ExtendWith(MockitoExtension.class)
class PaymentWebhookControllerTest {
    private static final String WEBHOOK_SECRET = "test-webhook-secret";
    private static final String EVENT_ID = "evt_test_1";
    private static final String RAW_BODY = "{\"event\":\"test.ignored\"}";

    @Mock
    private PaymentWebhookEventRepository webhookEvents;
    @Mock
    private PaymentAttemptRepository paymentAttempts;
    @Mock
    private PaymentTransactionRepository paymentTransactions;
    @Mock
    private RestaurantOrderRepository orders;

    private RazorpayWebhookService webhooks;

    private RazorpayConfig config;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        webhooks = new RazorpayWebhookService(
                webhookEvents,
                paymentAttempts,
                paymentTransactions,
                orders);
        config = new RazorpayConfig();
        config.setWebhookSecret(WEBHOOK_SECRET);
        mockMvc = MockMvcBuilders.standaloneSetup(
                new PaymentController(null, webhooks, config))
                .build();
    }

    @Test
    void rejectsInvalidSignatureWithoutProcessingBody() throws Exception {
        mockMvc.perform(post("/api/payments/razorpay/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Razorpay-Signature", "invalid")
                        .header("x-razorpay-event-id", EVENT_ID)
                        .content(RAW_BODY))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(webhookEvents, paymentAttempts, paymentTransactions, orders);
    }

    @Test
    void verifiesAndForwardsTheExactRawBody() throws Exception {
        when(webhookEvents.findLockedByRazorpayEventId(EVENT_ID))
                .thenReturn(java.util.Optional.empty());
        when(webhookEvents.saveAndFlush(org.mockito.ArgumentMatchers.any(PaymentWebhookEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(webhookEvents.save(org.mockito.ArgumentMatchers.any(PaymentWebhookEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(post("/api/payments/razorpay/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Razorpay-Signature", signature(RAW_BODY))
                        .header("x-razorpay-event-id", EVENT_ID)
                        .content(RAW_BODY))
                .andExpect(status().isOk());

        ArgumentCaptor<PaymentWebhookEvent> eventCaptor =
                ArgumentCaptor.forClass(PaymentWebhookEvent.class);
        verify(webhookEvents).saveAndFlush(eventCaptor.capture());
        assertEquals(EVENT_ID, eventCaptor.getValue().getRazorpayEventId());
        assertEquals("test.ignored", eventCaptor.getValue().getEventType());
    }

    @Test
    void refusesToAcceptWebhooksWithoutAConfiguredSecret() throws Exception {
        config.setWebhookSecret("");

        mockMvc.perform(post("/api/payments/razorpay/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Razorpay-Signature", signature(RAW_BODY))
                        .header("x-razorpay-event-id", EVENT_ID)
                        .content(RAW_BODY))
                .andExpect(status().isServiceUnavailable());

        verifyNoInteractions(webhookEvents, paymentAttempts, paymentTransactions, orders);
    }

    @Test
    void acknowledgesConcurrentDuplicateAfterUniqueEventConstraintRejectsInsert() throws Exception {
        PaymentWebhookEvent processed = new PaymentWebhookEvent();
        processed.setRazorpayEventId(EVENT_ID);
        processed.setProcessingStatus("PROCESSED");
        when(webhookEvents.findLockedByRazorpayEventId(EVENT_ID))
                .thenReturn(java.util.Optional.empty());
        when(webhookEvents.saveAndFlush(org.mockito.ArgumentMatchers.any(PaymentWebhookEvent.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate event"));
        when(webhookEvents.findByRazorpayEventId(EVENT_ID))
                .thenReturn(java.util.Optional.of(processed));

        mockMvc.perform(post("/api/payments/razorpay/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Razorpay-Signature", signature(RAW_BODY))
                        .header("x-razorpay-event-id", EVENT_ID)
                        .content(RAW_BODY))
                .andExpect(status().isOk());
    }

    private String signature(String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(
                WEBHOOK_SECRET.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
    }
}
