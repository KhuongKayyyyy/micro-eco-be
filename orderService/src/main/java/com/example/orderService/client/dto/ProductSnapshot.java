package com.example.orderService.client.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductSnapshot {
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
