package com.example.productService.dto.brand;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class BrandResponse {
    private String id;
    private String name;
    private String image;
    private List<String> categoryIds;
}
