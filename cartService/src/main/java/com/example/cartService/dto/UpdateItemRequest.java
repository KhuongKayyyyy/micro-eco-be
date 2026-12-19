package com.example.cartService.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class UpdateItemRequest {
    @Min(1)
    private Integer quantity;

    private Boolean selected;
}
