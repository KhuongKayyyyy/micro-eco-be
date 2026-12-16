package com.example.cartService.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AddItemRequest {
    @NotBlank
    private String productId;

    private String sku;

    @NotNull
    @Min(1)
    private Integer quantity;
}
