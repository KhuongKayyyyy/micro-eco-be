package com.example.productService.controller;

import com.example.productService.dto.product_category.ProductCategoryRequest;
import com.example.productService.dto.product_category.ProductCategoryResponse;
import com.example.productService.service.ProductCategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/product-categories")
@RequiredArgsConstructor
public class ProductCategoryController {
    private final ProductCategoryService productCategoryService;
    @PostMapping
    public ProductCategoryResponse create(@RequestBody @Valid ProductCategoryRequest request) {
        return productCategoryService.create(request);
    }

    @GetMapping
    public List<ProductCategoryResponse> getAll() {
        return productCategoryService.getAll();
    }

    @GetMapping("/{id}")
    public ProductCategoryResponse getById(@PathVariable String id) {
        return productCategoryService.getById(id);
    }

    @GetMapping("/byParent/{parentId}")
    public List<ProductCategoryResponse> getByParentId(@PathVariable String parentId) {
        return productCategoryService.findByParentId(parentId);
    }

    @GetMapping("/rootCategory")
    public List<ProductCategoryResponse> getRootCategory() {
        return productCategoryService.findByParentIdIsNull();
    }

    @PutMapping("/{id}")
    public ProductCategoryResponse update(@PathVariable String id,
                                          @RequestBody @Valid ProductCategoryRequest request) {
        return productCategoryService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        productCategoryService.delete(id);
    }
}
