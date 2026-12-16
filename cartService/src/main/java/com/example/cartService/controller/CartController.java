package com.example.cartService.controller;

import com.example.cartService.dto.*;
import com.example.cartService.service.CartService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
public class CartController {
    private final CartService cartService;

    @GetMapping
    public CartResponse getCart(@RequestHeader("X-User-Id") String userId) {
        return cartService.getCart(userId);
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public CartResponse addItem(@RequestHeader("X-User-Id") String userId,
                                @RequestBody @Valid AddItemRequest request) {
        return cartService.addItem(userId, request);
    }

    @PutMapping("/items/{itemId}")
    public CartResponse updateItem(@RequestHeader("X-User-Id") String userId,
                                   @PathVariable String itemId,
                                   @RequestBody @Valid UpdateItemRequest request) {
        return cartService.updateItem(userId, itemId, request);
    }

    @DeleteMapping("/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeItem(@RequestHeader("X-User-Id") String userId,
                           @PathVariable String itemId) {
        cartService.removeItem(userId, itemId);
    }

    @DeleteMapping("/items")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearCart(@RequestHeader("X-User-Id") String userId) {
        cartService.clearCart(userId);
    }

    @PostMapping("/apply-voucher")
    public CartResponse applyVoucher(@RequestHeader("X-User-Id") String userId,
                                     @RequestBody @Valid ApplyVoucherRequest request) {
        return cartService.applyVoucher(userId, request);
    }

    @DeleteMapping("/voucher")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeVoucher(@RequestHeader("X-User-Id") String userId) {
        cartService.removeVoucher(userId);
    }

    @PostMapping("/select-shipping-address")
    public CartResponse selectShippingAddress(@RequestHeader("X-User-Id") String userId,
                                              @RequestBody @Valid SelectAddressRequest request) {
        return cartService.selectShippingAddress(userId, request);
    }

    @GetMapping("/preview-checkout")
    public CheckoutPreviewResponse previewCheckout(@RequestHeader("X-User-Id") String userId) {
        return cartService.previewCheckout(userId);
    }
}
