package com.example.productService.dto.internal;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class ProductSnapshotResponse {
    private String productId;
    private String sku;
    private String name;
    private String configName;
    private String color;
    private String brandName;
    private String thumbnail;
    private BigDecimal listPrice;
    private BigDecimal salePrice;
    private BigDecimal vat;
    private Integer warrantyMonths;
}
