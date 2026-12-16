package com.example.cartService.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class CartSnapshotResponse {
    private String cartId;
    private String userId;
    private List<SnapshotItem> items;
    private BigDecimal subtotal;
    private String voucherCode;
    private BigDecimal voucherDiscount;
    private BigDecimal total;
    private String selectedAddressId;

    @Data
    @Builder
    public static class SnapshotItem {
        private String productId;
        private String sku;
        private String productName;
        private String thumbnail;
        private BigDecimal unitPrice;
        private Integer quantity;
        private BigDecimal lineTotal;
    }
}
