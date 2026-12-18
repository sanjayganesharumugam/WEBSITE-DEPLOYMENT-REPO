package com.restaurantelegance.controller;

import com.restaurantelegance.dto.DishRequest;
import com.restaurantelegance.entity.Dish;
import com.restaurantelegance.service.MenuService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/menu")
public class MenuController {
    private final MenuService menu;
    public MenuController(MenuService menu) { this.menu = menu; }
    @GetMapping public List<Dish> list(@RequestParam(required = false) String category) { return menu.list(category); }
    @GetMapping("/admin") @PreAuthorize("hasRole('ADMIN')")
    public List<Dish> listAll() { return menu.listAll(); }
    @GetMapping("/{id}") public Dish get(@PathVariable Long id) { return menu.get(id); }
    @PostMapping @PreAuthorize("hasRole('ADMIN')")
    public Dish create(@Valid @RequestBody DishRequest request) { return menu.create(request); }
    @PutMapping("/{id}") @PreAuthorize("hasRole('ADMIN')")
    public Dish update(@PathVariable Long id, @Valid @RequestBody DishRequest request) { return menu.update(id, request); }
    @DeleteMapping("/{id}") @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable Long id) { menu.delete(id); }
}
