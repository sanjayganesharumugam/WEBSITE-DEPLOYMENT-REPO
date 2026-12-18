package com.restaurantelegance.service;

import com.restaurantelegance.dto.DishRequest;
import com.restaurantelegance.entity.Dish;
import com.restaurantelegance.exception.ResourceNotFoundException;
import com.restaurantelegance.repository.DishRepository;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class MenuService {
    private final DishRepository dishes;
    public MenuService(DishRepository dishes) { this.dishes = dishes; }

    public List<Dish> list(String category) {
        return category == null || category.isBlank()
                ? dishes.findByAvailableTrueOrderByCategoryAscNameAsc()
                : dishes.findByCategoryIgnoreCaseAndAvailableTrueOrderByNameAsc(category.trim());
    }
    public List<Dish> listAll() { return dishes.findAll(); }
    public Dish get(Long id) { return dishes.findById(id).orElseThrow(() -> new ResourceNotFoundException("Dish not found")); }
    public Dish create(DishRequest request) { return dishes.save(fromRequest(new Dish(), request)); }
    public Dish update(Long id, DishRequest request) { return dishes.save(fromRequest(get(id), request)); }
    public void delete(Long id) { dishes.delete(get(id)); }
    private Dish fromRequest(Dish dish, DishRequest request) {
        dish.setName(request.name().trim());
        dish.setDescription(request.description());
        dish.setCategory(request.category().trim());
        dish.setPrice(request.price());
        dish.setImageUrl(request.imageUrl());
        dish.setAvailable(request.available());
        return dish;
    }
}
