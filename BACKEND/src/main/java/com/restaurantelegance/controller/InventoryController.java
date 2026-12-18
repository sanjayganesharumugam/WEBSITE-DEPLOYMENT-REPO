package com.restaurantelegance.controller;

import com.restaurantelegance.dto.InventoryRequest;
import com.restaurantelegance.entity.InventoryItem;
import com.restaurantelegance.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/inventory")
@PreAuthorize("hasRole('ADMIN')")
public class InventoryController {
    private final InventoryService inventory;
    public InventoryController(InventoryService inventory) { this.inventory = inventory; }
    @GetMapping public List<InventoryItem> list() { return inventory.list(); }
    @PostMapping public InventoryItem create(@Valid @RequestBody InventoryRequest request) { return inventory.create(request); }
    @PutMapping("/{id}") public InventoryItem update(@PathVariable Long id, @Valid @RequestBody InventoryRequest request) {
        return inventory.update(id, request);
    }
    @DeleteMapping("/{id}") public void delete(@PathVariable Long id) { inventory.delete(id); }
}
