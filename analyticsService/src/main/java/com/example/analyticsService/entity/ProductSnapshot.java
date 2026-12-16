package com.example.analyticsService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;

@Document(collection = "analytics_product_snapshots")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductSnapshot {

    @Id
    private String id;

    private String productId;
    private String name;
    private String brandName;
    private String categoryName;
    private BigDecimal price;
}
