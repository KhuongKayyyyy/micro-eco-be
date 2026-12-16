package com.example.productService.dto.brand;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

@Data
public class BrandRequest {

    @NotBlank
    private String name;
    @NotBlank
    private String image;
    private List<String> categoryIds;
}
