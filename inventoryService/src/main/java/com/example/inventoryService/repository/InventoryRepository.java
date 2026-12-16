package com.example.inventoryService.repository;

import com.example.inventoryService.entity.Inventory;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface InventoryRepository extends MongoRepository<Inventory, String> {
    Optional<Inventory> findBySku(String sku);
    Optional<Inventory> findByProductId(String productId);
    boolean existsBySku(String sku);
}
