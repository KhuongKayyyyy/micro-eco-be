package com.example.productService.dto.product;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ProductStatusUpdateRequest {
    @NotBlank
    private String status; // ACTIVE, INACTIVE, DISCONTINUED
}
