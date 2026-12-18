package com.restaurantelegance.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "CART_ITEM", uniqueConstraints = @UniqueConstraint(columnNames = {"USER_ID", "DISH_ID"}))
public class CartItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "USER_ID", nullable = false)
    private User user;
    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "DISH_ID", nullable = false)
    private Dish dish;
    @Column(nullable = false)
    private int quantity;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Dish getDish() { return dish; }
    public void setDish(Dish dish) { this.dish = dish; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
}
