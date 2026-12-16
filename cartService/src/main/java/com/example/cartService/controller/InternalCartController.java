package com.example.cartService.controller;

import com.example.cartService.dto.CartSnapshotResponse;
import com.example.cartService.service.CartService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/v1/cart")
@RequiredArgsConstructor
public class InternalCartController {
    private final CartService cartService;

    @PostMapping("/{userId}/lock-for-checkout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void lockForCheckout(@PathVariable String userId) {
        cartService.lockCartForCheckout(userId);
    }

    @PostMapping("/{userId}/release-lock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void releaseLock(@PathVariable String userId) {
        cartService.releaseCartLock(userId);
    }

    @GetMapping("/{userId}/snapshot")
    public CartSnapshotResponse getSnapshot(@PathVariable String userId) {
        return cartService.getCartSnapshot(userId);
    }
}
