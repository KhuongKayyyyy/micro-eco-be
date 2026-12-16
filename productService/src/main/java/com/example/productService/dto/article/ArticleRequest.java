package com.example.productService.dto.article;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ArticleRequest {
    @NotBlank
    private String name;

    @NotBlank
    private String image;

    @NotBlank
    private String link;

    @NotNull
    private String publishedAt;

    @NotBlank
    private String categoryId;
}

