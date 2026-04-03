package com.example.productService.dto.brand;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class BrandResponse {
    private String id;
    private String name;
    private String image;
}
