package com.example.productService.dto.product;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class SearchSuggestResponse {
    private List<SuggestItem> suggestions;

    @Data
    @Builder
    public static class SuggestItem {
        private String type; // PRODUCT, CATEGORY, BRAND
        private String id;
        private String text;
        private String thumbnail;
    }
}
