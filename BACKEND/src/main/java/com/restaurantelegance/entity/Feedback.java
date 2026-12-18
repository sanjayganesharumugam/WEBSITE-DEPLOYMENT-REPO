package com.restaurantelegance.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "FEEDBACK", uniqueConstraints = @UniqueConstraint(columnNames = "ORDER_ID"))
public class Feedback {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "USER_ID", nullable = false)
    private User user;
    @Column(name = "ORDER_ID", nullable = false)
    private Long orderId;
    @Column(nullable = false)
    private int rating;
    @Column(nullable = false, length = 2000)
    private String comments;
    @Column(nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }
    public String getComments() { return comments; }
    public void setComments(String comments) { this.comments = comments; }
    public Instant getCreatedAt() { return createdAt; }
}
