package com.example.productService.dto.brand;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class BrandRequest {

    @NotBlank
    private String name;
    @NotBlank
    private String image;
}
