package com.example.productService.controller;

import com.example.productService.dto.internal.BatchProductRequest;
import com.example.productService.dto.internal.ProductSnapshotResponse;
import com.example.productService.dto.product.ProductSummaryResponse;
import com.example.productService.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/internal/v1/products")
@RequiredArgsConstructor
public class InternalProductController {
    private final ProductService productService;

    @PostMapping("/batch-ids")
    public List<ProductSummaryResponse> getByBatchIds(@RequestBody @Valid BatchProductRequest request) {
        return productService.getByIds(request.getProductIds());
    }

    @GetMapping("/{productId}/snapshot")
    public ProductSnapshotResponse getSnapshot(@PathVariable String productId) {
        return productService.getSnapshot(productId);
    }
}
