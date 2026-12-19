package com.example.orderService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderItemRecord {
    private String productId;
    private String sku;
    private String productName;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal lineTotal;
    /** SKU image copied from the product snapshot at checkout. */
    private String thumbnail;
    /** Human readable variant, e.g. "256GB / Black", copied from the product snapshot at checkout. */
    private String variantLabel;
}
