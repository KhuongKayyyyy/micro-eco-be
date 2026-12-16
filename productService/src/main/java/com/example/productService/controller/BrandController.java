package com.example.productService.controller;

import com.example.productService.dto.brand.BrandRequest;
import com.example.productService.dto.brand.BrandResponse;
import com.example.productService.service.BrandService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Brand", description = "Brands")
@RequestMapping("/brand")
@RequiredArgsConstructor
public class BrandController {
    private final BrandService brandService;

    @Operation(summary = "Create a brand", description = "Name must be unique. categoryIds: root categories the brand sells in.")
    @PostMapping
    public BrandResponse create(@RequestBody @Valid BrandRequest request) {
        return brandService.create(request);
    }

    @Operation(summary = "List all brands")
    @GetMapping
    public List<BrandResponse> getAll()
    {
        return brandService.findAll();
    }


    @Operation(summary = "Get a brand by id")
    @GetMapping("/{id}")
    public BrandResponse findById(@Parameter(description = "Id (ObjectId)") @PathVariable String id) {
        return brandService.findById(id);
    }

    @Operation(summary = "Brands by category", description = "Brands that have products in the category (root or sub-category) or whose categoryIds contain it.")
    @GetMapping("/by-category/{categoryId}")
    public List<BrandResponse> findByCategoryId(@Parameter(description = "Category id") @PathVariable String categoryId) {
        return brandService.findByCategoryId(categoryId);
    }

}
