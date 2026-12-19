package com.example.searchService.controller;

import com.example.searchService.service.SearchService;
import com.example.searchService.service.SearchService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Search", description = "Public product search, suggestions and filters. Internal indexing endpoints are service-to-service only and blocked by the API gateway.")
@RequiredArgsConstructor
public class SearchController {
    private final SearchService searchService;

    @Operation(summary = "Search products", description = "Public. Full-text search with optional brand, category and price filters, sorting and paging (page starts at 0).")
    @ApiResponse(responseCode = "400", description = "Invalid query (e.g. negative page or size below 1)")
    @GetMapping("/api/v1/search/products")
    public SearchResponse search(@ModelAttribute @Valid SearchQuery request) {
        return searchService.search(request);
    }

    @Operation(summary = "Suggest keywords", description = "Public. Autocomplete suggestions for a partial keyword.")
    @GetMapping("/api/v1/search/suggest")
    public SuggestResponse suggest(@Parameter(description = "Partial keyword typed by the user", required = true) @RequestParam String keyword) {
        return searchService.suggest(keyword);
    }

    @Operation(summary = "Trending keywords", description = "Public. Most searched keywords.")
    @GetMapping("/api/v1/search/trending-keywords")
    public TrendingKeywordsResponse trendingKeywords() {
        return searchService.trendingKeywords();
    }

    @Operation(summary = "Filter metadata", description = "Public. Available brands, categories and price range for building search filters.")
    @GetMapping("/api/v1/search/filter-metadata")
    public FilterMetadataResponse filterMetadata() {
        return searchService.filterMetadata();
    }

    @Tag(name = "Internal - Search", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Index a product", description = "Service-to-service only, blocked by the API gateway. Adds or updates a product in the search index.")
    @ApiResponse(responseCode = "400", description = "Validation failed (productId, name and price are required)")
    @PostMapping("/internal/v1/search/index/products")
    public IndexResponse indexProduct(@RequestBody @Valid IndexProductRequest request) {
        return searchService.indexProduct(request);
    }

    @Tag(name = "Internal - Search", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Index many products", description = "Service-to-service only, blocked by the API gateway. Upserts a batch of products (used by the product-side full reindex).")
    @ApiResponse(responseCode = "400", description = "Validation failed (products is required; each item needs productId, name and price)")
    @PostMapping("/internal/v1/search/index/products/batch")
    public IndexResponse indexProductsBatch(@RequestBody @Valid IndexProductsBatchRequest request) {
        return searchService.indexProductsBatch(request);
    }

    @Tag(name = "Internal - Search", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Remove a product from the index", description = "Service-to-service only, blocked by the API gateway.")
    @DeleteMapping("/internal/v1/search/index/products/{productId}")
    public void deleteProductIndex(@Parameter(description = "Product id") @PathVariable String productId) {
        searchService.deleteProductIndex(productId);
    }

    @Tag(name = "Internal - Search", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Index status after a rebuild", description = "Service-to-service only, blocked by the API gateway. Returns the number of indexed documents. The rebuild itself is driven by productService (POST /internal/v1/products/reindex-search), which pushes all products to the batch index endpoint.")
    @PostMapping("/internal/v1/search/reindex/full")
    public IndexResponse reindexFull() {
        return searchService.reindexFull();
    }
}
