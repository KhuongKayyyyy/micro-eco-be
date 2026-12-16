package com.example.productService.dto.internal;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class BatchProductRequest {
    @NotEmpty
    private List<String> productIds;
}
