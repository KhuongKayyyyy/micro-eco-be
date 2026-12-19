package com.example.cartService.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class CartResponse {
    private String cartId;
    private String userId;
    private List<CartItemResponse> items;
    private Integer totalItems;
    private BigDecimal subtotal;
    private String voucherCode;
    private BigDecimal voucherDiscount;
    private BigDecimal total;
    private String selectedAddressId;
    private Boolean locked;

    @Data
    @Builder
    public static class CartItemResponse {
        private String itemId;
        private String productId;
        private String sku;
        private String productName;
        private String thumbnail;
        private BigDecimal unitPrice;
        private Integer quantity;
        private BigDecimal lineTotal;
        private Boolean selected;
        private Boolean inStock;
        /** Units currently available in inventory; null when the inventory service is unavailable. */
        private Integer availableQuantity;
    }
}
