package com.example.productService.controller;

import com.example.productService.dto.brand.BrandRequest;
import com.example.productService.dto.brand.BrandResponse;
import com.example.productService.dto.product_category.ProductCategoryRequest;
import com.example.productService.dto.product_category.ProductCategoryResponse;
import com.example.productService.service.BrandService;
import com.example.productService.service.ProductCategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/brand")
@RequiredArgsConstructor
public class BrandController {
    private final BrandService brandService;

    @PostMapping
    public BrandResponse create(@RequestBody @Valid BrandRequest request) {
        return brandService.create(request);
    }

    @GetMapping
    public List<BrandResponse> getAll()
    {
        return brandService.findAll();
    }


    @GetMapping({"/id"})
    public BrandResponse findById(@RequestParam @Valid String id)
    {
        return brandService.findById(id);
    }

}
