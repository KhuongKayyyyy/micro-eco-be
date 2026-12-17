package com.example.cartService.controller;

import com.example.cartService.dto.*;
import com.example.cartService.service.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Guest Cart", description = "Cart of an anonymous visitor, identified by a cart token. Accepts USER or GUEST tokens; merging into a user cart requires a USER token.")
@SecurityRequirement(name = "bearerAuth")
@RequestMapping("/api/v1/guest-cart")
@RequiredArgsConstructor
public class GuestCartController {
    private final CartService cartService;

    @Operation(summary = "Get a guest cart", description = "Returns the guest cart identified by the cart token.")
    @ApiResponse(responseCode = "404", description = "Guest cart not found")
    @GetMapping("/{cartToken}")
    public CartResponse getGuestCart(@Parameter(description = "Guest cart token") @PathVariable String cartToken) {
        return cartService.getGuestCart(cartToken);
    }

    @Operation(summary = "Add an item to a guest cart", description = "Adds a SKU to the guest cart. Prices are taken from the product service.")
    @ApiResponse(responseCode = "201", description = "Item added; returns the updated guest cart")
    @ApiResponse(responseCode = "400", description = "Invalid request or SKU does not belong to the product")
    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public CartResponse addItem(@Parameter(description = "Guest cart token", required = true) @RequestHeader("X-Cart-Token") String cartToken,
                                @RequestBody @Valid AddItemRequest request) {
        return cartService.addItemToGuestCart(cartToken, request);
    }

    @Operation(summary = "Merge a guest cart into the user cart", description = "Call after login to move the guest cart items into the signed-in user's cart.")
    @ApiResponse(responseCode = "204", description = "Guest cart merged")
    @ApiResponse(responseCode = "401", description = "Missing or invalid USER token")
    @ApiResponse(responseCode = "404", description = "Guest cart not found")
    @PostMapping("/merge-to-user")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void mergeToUser(@Parameter(description = "Guest cart token", required = true) @RequestHeader("X-Cart-Token") String cartToken,
                            @Parameter(description = "Id of the signed-in user (set by the gateway)", required = true) @RequestHeader("X-User-Id") String userId) {
        cartService.mergeGuestCartToUser(cartToken, userId);
    }
}
