package com.example.productService.controller;

import com.example.productService.dto.product.*;
import com.example.productService.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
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

    @GetMapping("/suggest")
    public SearchSuggestResponse suggest(@RequestParam String keyword) {
        return productService.suggest(keyword);
    }

    @GetMapping("/compare")
    public ProductCompareResponse compare(@RequestParam List<String> ids) {
        return productService.compare(ids);
    }

    @GetMapping("/{id}")
    public ProductResponse getById(@PathVariable String id) {
        return productService.getById(id);
    }

    @GetMapping("/{id}/detail")
    public ProductDetailResponse getDetailById(@PathVariable String id) {
        return productService.getDetailById(id);
    }

    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable String id,
                                  @RequestBody @Valid ProductRequest request) {
        return productService.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public void updateStatus(@PathVariable String id,
                             @RequestBody @Valid ProductStatusUpdateRequest request) {
        productService.updateStatus(id, request.getStatus());
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        productService.delete(id);
    }
}

