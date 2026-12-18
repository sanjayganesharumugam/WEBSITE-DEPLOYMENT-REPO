package com.restaurantelegance.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "PAYMENT_TRANSACTION", uniqueConstraints = {
        @UniqueConstraint(
                name = "UQ_PAY_TX_GATEWAY_PAYMENT",
                columnNames = {"GATEWAY_CODE", "GATEWAY_PAYMENT_ID"})
})
public class PaymentTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID", nullable = false)
    private Long id;

    @Column(name = "GATEWAY_CODE", nullable = false, length = 30)
    private String gatewayCode = "RAZORPAY";

    @Column(name = "GATEWAY_PAYMENT_ID", nullable = false, length = 100)
    private String gatewayPaymentId;

    @Column(name = "ORDER_ID")
    private Long orderId;

    @Column(name = "PAYMENT_ATTEMPT_ID")
    private Long paymentAttemptId;

    @Column(name = "AMOUNT_PAISE", precision = 12, scale = 0)
    private Long amountPaise;

    @Column(name = "CURRENCY", nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "PAYMENT_METHOD", length = 30)
    private String paymentMethod;

    @Column(name = "GATEWAY_STATUS", length = 30)
    private String gatewayStatus;

    @Column(name = "CAPTURED_AT")
    private Instant capturedAt;

    @Column(name = "FIRST_SEEN_AT", nullable = false)
    private Instant firstSeenAt;

    @Column(name = "UPDATED_AT", nullable = false)
    private Instant updatedAt;

    @Column(name = "CLASSIFICATION", nullable = false, length = 30)
    private String classification = "UNMATCHED";

    @Column(name = "IS_PRIMARY", nullable = false, precision = 1, scale = 0)
    private boolean primary;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (firstSeenAt == null) firstSeenAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    public Long getId() { return id; }
    public String getGatewayCode() { return gatewayCode; }
    public void setGatewayCode(String gatewayCode) { this.gatewayCode = gatewayCode; }
    public String getGatewayPaymentId() { return gatewayPaymentId; }
    public void setGatewayPaymentId(String gatewayPaymentId) { this.gatewayPaymentId = gatewayPaymentId; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getPaymentAttemptId() { return paymentAttemptId; }
    public void setPaymentAttemptId(Long paymentAttemptId) { this.paymentAttemptId = paymentAttemptId; }
    public Long getAmountPaise() { return amountPaise; }
    public void setAmountPaise(Long amountPaise) { this.amountPaise = amountPaise; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getGatewayStatus() { return gatewayStatus; }
    public void setGatewayStatus(String gatewayStatus) { this.gatewayStatus = gatewayStatus; }
    public Instant getCapturedAt() { return capturedAt; }
    public void setCapturedAt(Instant capturedAt) { this.capturedAt = capturedAt; }
    public Instant getFirstSeenAt() { return firstSeenAt; }
    public void setFirstSeenAt(Instant firstSeenAt) { this.firstSeenAt = firstSeenAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public String getClassification() { return classification; }
    public void setClassification(String classification) { this.classification = classification; }
    public boolean isPrimary() { return primary; }
    public void setPrimary(boolean primary) { this.primary = primary; }
}
