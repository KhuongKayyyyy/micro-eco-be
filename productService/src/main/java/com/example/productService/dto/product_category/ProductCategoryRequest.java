package com.example.productService.dto.product_category;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ProductCategoryRequest {

    @NotBlank
    private String name;
    private String image;
    private String parentId;

}
