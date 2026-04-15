package com.example.productService.controller;

import com.example.productService.dto.product.ProductRequest;
import com.example.productService.dto.product.ProductCreateResponse;
import com.example.productService.dto.product.ProductFilterRequest;
import com.example.productService.dto.product.ProductResponse;
import com.example.productService.dto.product.ProductSummaryResponse;
import com.example.productService.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {
    private final ProductService productService;

    @PostMapping
    public ProductCreateResponse create(@RequestBody @Valid ProductRequest request) {
        return productService.create(request);
    }

    @GetMapping
    public List<ProductSummaryResponse> getAll() {
        return productService.getAll();
    }

    @GetMapping("/highest-price")
    public Long getHighestPrice(@RequestParam(required = false) String brandId,
                                @RequestParam(required = false) String categoryId) {
        return productService.getHighestPrice(brandId, categoryId);
    }

    @GetMapping("/search")
    public Page<ProductSummaryResponse> search(@Valid @ModelAttribute ProductFilterRequest request) {
        return productService.search(request);
    }

    @GetMapping("/{id}")
    public ProductResponse getById(@PathVariable String id) {
        return productService.getById(id);
    }

    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable String id,
                                  @RequestBody @Valid ProductRequest request) {
        return productService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        productService.delete(id);
    }
}

