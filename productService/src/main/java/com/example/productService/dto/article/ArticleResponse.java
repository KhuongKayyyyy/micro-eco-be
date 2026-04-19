package com.example.productService.dto.article;

import com.example.productService.dto.product_category.ProductCategoryResponse;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ArticleResponse {
    private String id;
    private String name;
    private String image;
    private String link;
    private String publishedAt;
    private ProductCategoryResponse category;
}

