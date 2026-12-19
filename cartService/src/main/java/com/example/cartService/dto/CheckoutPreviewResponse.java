package com.example.cartService.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class CheckoutPreviewResponse {
    private String cartId;
    private List<CheckoutItem> items;
    private BigDecimal subtotal;
    private BigDecimal voucherDiscount;
    private BigDecimal shippingFee;
    private BigDecimal total;
    private AddressInfo shippingAddress;

    @Data
    @Builder
    public static class CheckoutItem {
        private String productId;
        private String sku;
        private String productName;
        private String thumbnail;
        private BigDecimal unitPrice;
        private Integer quantity;
        private BigDecimal lineTotal;
    }

    @Data
    @Builder
    public static class AddressInfo {
        private String addressId;
        private String fullName;
        private String phone;
        private String fullAddress;
        private String line1;
        private String ward;
        private String district;
        private String city;
    }
}
