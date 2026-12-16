package com.example.cartService.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateItemRequest {
    @NotNull
    @Min(1)
    private Integer quantity;

    private Boolean selected;
}
