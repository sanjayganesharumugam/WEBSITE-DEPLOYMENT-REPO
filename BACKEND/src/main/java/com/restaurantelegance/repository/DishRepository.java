package com.restaurantelegance.repository;

import com.restaurantelegance.entity.Dish;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface DishRepository extends JpaRepository<Dish, Long> {
    List<Dish> findByAvailableTrueOrderByCategoryAscNameAsc();
    List<Dish> findByCategoryIgnoreCaseAndAvailableTrueOrderByNameAsc(String category);
}
