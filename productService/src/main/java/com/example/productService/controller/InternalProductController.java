package com.example.productService.controller;

import com.example.productService.dto.internal.BatchProductRequest;
import com.example.productService.dto.internal.ProductSnapshotResponse;
import com.example.productService.dto.internal.ReindexSearchResponse;
import com.example.productService.dto.product.ProductSummaryResponse;
import com.example.productService.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Internal - Product", description = "Internal APIs for other services (cart, order...). Not exposed through the gateway.")
@RequestMapping("/internal/v1/products")
@RequiredArgsConstructor
public class InternalProductController {
    private final ProductService productService;

    @Operation(summary = "Rebuild the search index", description = "Pages through all products and pushes them to SearchService in batches (search.index.batch-size). Returns total, indexed and failed counts. Synchronous; run it after bulk imports.")
    @PostMapping("/reindex-search")
    public ReindexSearchResponse reindexSearch() {
        return productService.reindexSearch();
    }

    @Operation(summary = "Get products by a list of ids", description = "Body: { productIds: [...] }.")
    @PostMapping("/batch-ids")
    public List<ProductSummaryResponse> getByBatchIds(@RequestBody @Valid BatchProductRequest request) {
        return productService.getByIds(request.getProductIds());
    }

    @Operation(summary = "Product snapshot for orders", description = "Immutable data at order time: name, brand, thumbnail, price, VAT, warranty.")
    @GetMapping("/{productId}/snapshot")
    public ProductSnapshotResponse getSnapshot(@Parameter(description = "Product id") @PathVariable String productId) {
        return productService.getSnapshot(productId);
    }

    @Operation(summary = "SKU snapshot for orders",
            description = "Price, list price, colour and thumbnail of one SKU. Cart and order must take prices from here, never from the client.")
    @GetMapping("/skus/{sku}")
    public ProductSnapshotResponse getSkuSnapshot(@Parameter(description = "SKU code") @PathVariable String sku) {
        return productService.getSkuSnapshot(sku);
    }
}
