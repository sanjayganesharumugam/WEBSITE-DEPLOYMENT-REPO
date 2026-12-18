package com.restaurantelegance.service;

import com.restaurantelegance.dto.InventoryRequest;
import com.restaurantelegance.entity.InventoryItem;
import com.restaurantelegance.exception.ResourceNotFoundException;
import com.restaurantelegance.repository.InventoryRepository;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class InventoryService {
    private final InventoryRepository inventory;
    public InventoryService(InventoryRepository inventory) { this.inventory = inventory; }
    public List<InventoryItem> list() { return inventory.findAllByOrderByNameAsc(); }
    public InventoryItem create(InventoryRequest request) { return inventory.save(from(new InventoryItem(), request)); }
    public InventoryItem update(Long id, InventoryRequest request) {
        InventoryItem item = inventory.findById(id).orElseThrow(() -> new ResourceNotFoundException("Inventory item not found"));
        return inventory.save(from(item, request));
    }
    public void delete(Long id) {
        if (!inventory.existsById(id)) throw new ResourceNotFoundException("Inventory item not found");
        inventory.deleteById(id);
    }
    private InventoryItem from(InventoryItem item, InventoryRequest request) {
        item.setName(request.name().trim()); item.setUnit(request.unit().trim());
        item.setQuantity(request.quantity()); item.setLowStockThreshold(request.lowStockThreshold());
        return item;
    }
}
