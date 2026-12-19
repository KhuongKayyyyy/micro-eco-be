package com.example.productService.dto.product;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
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
        /** Selling price of the product. */
        private BigDecimal price;
        /** Original price; equals price when there is no discount. */
        private BigDecimal listPrice;
        /** SKU code of the cheapest SKU, used to add the product to the cart. */
        private String sku;
    }
}
