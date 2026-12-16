package com.example.productService.service;

import com.example.productService.dto.article.ArticleRequest;
import com.example.productService.dto.article.ArticleResponse;

import java.util.List;

public interface ArticleService {
    ArticleResponse create(ArticleRequest request);

    List<ArticleResponse> getAll();

    List<ArticleResponse> getByCategoryId(String categoryId);

    ArticleResponse getById(String id);

    ArticleResponse update(String id, ArticleRequest request);

    void delete(String id);
}

