package com.example.searchService.controller;

import com.example.searchService.service.SearchService;
import com.example.searchService.service.SearchService.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class SearchController {
    private final SearchService searchService;

    @GetMapping("/api/v1/search/products")
    public SearchResponse search(@ModelAttribute @Valid SearchQuery request) {
        return searchService.search(request);
    }

    @GetMapping("/api/v1/search/suggest")
    public SuggestResponse suggest(@RequestParam String keyword) {
        return searchService.suggest(keyword);
    }

    @GetMapping("/api/v1/search/trending-keywords")
    public TrendingKeywordsResponse trendingKeywords() {
        return searchService.trendingKeywords();
    }

    @GetMapping("/api/v1/search/filter-metadata")
    public FilterMetadataResponse filterMetadata() {
        return searchService.filterMetadata();
    }

    @PostMapping("/internal/v1/search/index/products")
    public IndexResponse indexProduct(@RequestBody @Valid IndexProductRequest request) {
        return searchService.indexProduct(request);
    }

    @DeleteMapping("/internal/v1/search/index/products/{productId}")
    public void deleteProductIndex(@PathVariable String productId) {
        searchService.deleteProductIndex(productId);
    }

    @PostMapping("/internal/v1/search/reindex/full")
    public IndexResponse reindexFull() {
        return searchService.reindexFull();
    }
}
