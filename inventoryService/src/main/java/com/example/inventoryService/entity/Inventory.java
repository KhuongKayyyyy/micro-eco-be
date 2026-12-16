package com.example.inventoryService.entity;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "inventory")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Inventory {
    @Id
    private String id;

    @Indexed(unique = true)
    private String sku;

    private String productId;

    private Integer totalQuantity;

    private Integer reservedQuantity;

    private Integer availableQuantity;

    private Integer lowStockThreshold;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
