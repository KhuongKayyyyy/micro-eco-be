package com.example.cartService.controller;

import com.example.cartService.dto.CartSnapshotResponse;
import com.example.cartService.service.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Internal - Cart", description = "Service-to-service APIs used by the order service. Not exposed through the gateway (blocked by the API gateway).")
@RequestMapping("/internal/v1/cart")
@RequiredArgsConstructor
public class InternalCartController {
    private final CartService cartService;

    @Operation(summary = "Lock a cart for checkout", description = "Locks the user's cart so it cannot be modified while an order is being created.")
    @ApiResponse(responseCode = "204", description = "Cart locked")
    @ApiResponse(responseCode = "404", description = "Cart not found")
    @PostMapping("/{userId}/lock-for-checkout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void lockForCheckout(@Parameter(description = "User id") @PathVariable String userId) {
        cartService.lockCartForCheckout(userId);
    }

    @Operation(summary = "Release a cart lock", description = "Unlocks the cart, for example when checkout fails or is cancelled.")
    @ApiResponse(responseCode = "204", description = "Lock released")
    @ApiResponse(responseCode = "404", description = "Cart not found")
    @PostMapping("/{userId}/release-lock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void releaseLock(@Parameter(description = "User id") @PathVariable String userId) {
        cartService.releaseCartLock(userId);
    }

    @Operation(summary = "Cart snapshot for checkout", description = "Returns the cart content used by the order service to create an order.")
    @ApiResponse(responseCode = "404", description = "Cart not found")
    @GetMapping("/{userId}/snapshot")
    public CartSnapshotResponse getSnapshot(@Parameter(description = "User id") @PathVariable String userId) {
        return cartService.getCartSnapshot(userId);
    }
}
