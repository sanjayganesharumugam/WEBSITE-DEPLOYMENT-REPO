package com.restaurantelegance.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "PAYMENT_ATTEMPT", uniqueConstraints = {
        @UniqueConstraint(name = "UQ_PAYMENT_ATTEMPT_QR_ID", columnNames = "RAZORPAY_QR_CODE_ID"),
        @UniqueConstraint(name = "UQ_PAYMENT_ATTEMPT_PAYMENT_ID", columnNames = "RAZORPAY_PAYMENT_ID")
})
public class PaymentAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "ORDER_ID", nullable = false,
            foreignKey = @ForeignKey(name = "FK_PAYMENT_ATTEMPT_ORDER"))
    private RestaurantOrder order;

    @Column(name = "RAZORPAY_QR_CODE_ID", length = 100)
    private String razorpayQrCodeId;

    @Column(name = "RAZORPAY_PAYMENT_ID", length = 100)
    private String razorpayPaymentId;

    @Column(name = "ATTEMPT_STATUS", nullable = false, length = 20)
    private String attemptStatus;

    @Column(name = "AMOUNT_PAISE", nullable = false, precision = 12, scale = 0)
    private Long amountPaise;

    @Column(name = "CURRENCY", nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "QR_EXPIRES_AT", nullable = false)
    private Instant qrExpiresAt;

    @Column(name = "PAYMENT_METHOD", length = 30)
    private String paymentMethod;

    @Column(name = "GATEWAY_PAYMENT_STATUS", length = 30)
    private String gatewayPaymentStatus;

    @Column(name = "CREATED_AT", nullable = false)
    private Instant createdAt;

    @Column(name = "UPDATED_AT", nullable = false)
    private Instant updatedAt;

    @Column(name = "CONFIRMED_AT")
    private Instant confirmedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public RestaurantOrder getOrder() { return order; }
    public void setOrder(RestaurantOrder order) { this.order = order; }
    public String getRazorpayQrCodeId() { return razorpayQrCodeId; }
    public void setRazorpayQrCodeId(String razorpayQrCodeId) { this.razorpayQrCodeId = razorpayQrCodeId; }
    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }
    public String getAttemptStatus() { return attemptStatus; }
    public void setAttemptStatus(String attemptStatus) { this.attemptStatus = attemptStatus; }
    public Long getAmountPaise() { return amountPaise; }
    public void setAmountPaise(Long amountPaise) { this.amountPaise = amountPaise; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public Instant getQrExpiresAt() { return qrExpiresAt; }
    public void setQrExpiresAt(Instant qrExpiresAt) { this.qrExpiresAt = qrExpiresAt; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getGatewayPaymentStatus() { return gatewayPaymentStatus; }
    public void setGatewayPaymentStatus(String gatewayPaymentStatus) { this.gatewayPaymentStatus = gatewayPaymentStatus; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(Instant confirmedAt) { this.confirmedAt = confirmedAt; }
}
