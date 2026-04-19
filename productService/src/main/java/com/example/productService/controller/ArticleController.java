package com.example.productService.controller;

import com.example.productService.dto.article.ArticleRequest;
import com.example.productService.dto.article.ArticleResponse;
import com.example.productService.service.ArticleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
@RequestMapping("/articles")
@RequiredArgsConstructor
public class ArticleController {
    private final ArticleService articleService;

    @PostMapping
    public ArticleResponse create(@RequestBody @Valid ArticleRequest request) {
        return articleService.create(request);
    }

    @GetMapping
    public List<ArticleResponse> getAll() {
        return articleService.getAll();
    }

    @GetMapping("/by-category/{categoryId}")
    public List<ArticleResponse> getByCategoryId(@PathVariable String categoryId) {
        return articleService.getByCategoryId(categoryId);
    }

    @GetMapping("/{id}")
    public ArticleResponse getById(@PathVariable String id) {
        return articleService.getById(id);
    }

    @PutMapping("/{id}")
    public ArticleResponse update(@PathVariable String id,
                                  @RequestBody @Valid ArticleRequest request) {
        return articleService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        articleService.delete(id);
    }
}

