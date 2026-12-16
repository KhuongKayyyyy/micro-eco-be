package com.example.productService.mapper;

import com.example.productService.dto.article.ArticleRequest;
import com.example.productService.dto.article.ArticleResponse;
import com.example.productService.dto.product_category.ProductCategoryResponse;
import com.example.productService.entity.Article;

public class ArticleMapper {
    // publishedAt is now String in both request/entity/response so mappings stay direct.
    public static Article toEntity(ArticleRequest request) {
        return Article.builder()
                .name(request.getName())
                .image(request.getImage())
                .link(request.getLink())
                .publishedAt(request.getPublishedAt())
                .categoryId(request.getCategoryId())
                .build();
    }

    public static ArticleResponse toResponse(Article entity, ProductCategoryResponse category) {
        return ArticleResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .image(entity.getImage())
                .link(entity.getLink())
                .publishedAt(entity.getPublishedAt())
                .category(category)
                .build();
    }

    public static void updateEntity(Article entity, ArticleRequest request) {
        entity.setName(request.getName());
        entity.setImage(request.getImage());
        entity.setLink(request.getLink());
        entity.setPublishedAt(request.getPublishedAt());
        entity.setCategoryId(request.getCategoryId());
    }
}

