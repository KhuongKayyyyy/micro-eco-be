package com.example.productService.controller;

import com.example.productService.dto.article.ArticleRequest;
import com.example.productService.dto.article.ArticleResponse;
import com.example.productService.service.ArticleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Tag(name = "Article", description = "Articles / news by category")
@RequestMapping("/articles")
@RequiredArgsConstructor
public class ArticleController {
    private final ArticleService articleService;

    @Operation(summary = "Create an article")
    @PostMapping
    public ArticleResponse create(@RequestBody @Valid ArticleRequest request) {
        return articleService.create(request);
    }

    @Operation(summary = "List all articles")
    @GetMapping
    public List<ArticleResponse> getAll() {
        return articleService.getAll();
    }

    @Operation(summary = "Articles by category")
    @GetMapping("/by-category/{categoryId}")
    public List<ArticleResponse> getByCategoryId(@Parameter(description = "Category id") @PathVariable String categoryId) {
        return articleService.getByCategoryId(categoryId);
    }

    @Operation(summary = "Get an article by id")
    @GetMapping("/{id}")
    public ArticleResponse getById(@Parameter(description = "Id (ObjectId)") @PathVariable String id) {
        return articleService.getById(id);
    }

    @Operation(summary = "Update an article")
    @PutMapping("/{id}")
    public ArticleResponse update(@Parameter(description = "Id (ObjectId)") @PathVariable String id,
                                  @RequestBody @Valid ArticleRequest request) {
        return articleService.update(id, request);
    }

    @Operation(summary = "Delete an article")
    @DeleteMapping("/{id}")
    public void delete(@Parameter(description = "Id (ObjectId)") @PathVariable String id) {
        articleService.delete(id);
    }
}

