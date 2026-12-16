package com.example.productService.controller;

import com.example.productService.dto.product_category.ProductCategoryRequest;
import com.example.productService.dto.product_category.ProductCategoryResponse;
import com.example.productService.service.ProductCategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Category", description = "Product categories (root category -> sub-categories tree)")
@RequestMapping("/product-categories")
@RequiredArgsConstructor
public class ProductCategoryController {
    private final ProductCategoryService productCategoryService;
    @Operation(summary = "Create a category", description = "parentId = null means a root category.")
    @PostMapping
    public ProductCategoryResponse create(@RequestBody @Valid ProductCategoryRequest request) {
        return productCategoryService.create(request);
    }

    @Operation(summary = "List all categories")
    @GetMapping
    public List<ProductCategoryResponse> getAll() {
        return productCategoryService.getAll();
    }

    @Operation(summary = "Get a category by id")
    @GetMapping("/{id}")
    public ProductCategoryResponse getById(@Parameter(description = "Id (ObjectId)") @PathVariable String id) {
        return productCategoryService.getById(id);
    }

    @Operation(summary = "Sub-categories", description = "Sub-categories of a parent category.")
    @GetMapping("/byParent/{parentId}")
    public List<ProductCategoryResponse> getByParentId(@Parameter(description = "Parent category id") @PathVariable String parentId) {
        return productCategoryService.findByParentId(parentId);
    }

    @Operation(summary = "Root categories", description = "Phone, Laptop, Tablet, Smartwatch, Sound, Camera, Accessory.")
    @GetMapping("/rootCategory")
    public List<ProductCategoryResponse> getRootCategory() {
        return productCategoryService.findByParentIdIsNull();
    }

    @Operation(summary = "Update a category")
    @PutMapping("/{id}")
    public ProductCategoryResponse update(@Parameter(description = "Id (ObjectId)") @PathVariable String id,
                                          @RequestBody @Valid ProductCategoryRequest request) {
        return productCategoryService.update(id, request);
    }

    @Operation(summary = "Delete a category")
    @DeleteMapping("/{id}")
    public void delete(@Parameter(description = "Id (ObjectId)") @PathVariable String id) {
        productCategoryService.delete(id);
    }
}
