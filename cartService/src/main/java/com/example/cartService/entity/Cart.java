package com.example.cartService.entity;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "cart")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Cart {
    @Id
    private String id;

    @Indexed
    private String userId;

    @Indexed
    private String guestToken; // for guest cart

    @Builder.Default
    private List<CartItem> items = new ArrayList<>();

    private String voucherCode;

    private BigDecimal voucherDiscount;

    private String selectedAddressId;

    private Boolean locked;

    private LocalDateTime lockedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CartItem {
        private String itemId;
        private String productId;
        private String sku;
        private String productName;
        private String thumbnail;
        private BigDecimal unitPrice;
        private Integer quantity;
        private Boolean selected;
        private LocalDateTime addedAt;
    }
}
