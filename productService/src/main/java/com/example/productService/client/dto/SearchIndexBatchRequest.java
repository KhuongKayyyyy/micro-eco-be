package com.example.productService.client.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Mirrors searchService {@code IndexProductsBatchRequest}. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SearchIndexBatchRequest {
    private List<SearchIndexProduct> products;
}
