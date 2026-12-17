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
@Tag(name = "Cart", description = "Shopping cart of a signed-in user (USER or GUEST token). The user id is injected by the gateway as X-User-Id.")
@SecurityRequirement(name = "bearerAuth")
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
public class CartController {
    private final CartService cartService;

    private static final String USER_ID_DESC = "Id of the current user (set by the gateway from the access token)";

    @Operation(summary = "Get the current cart", description = "Returns the cart with items, voucher, shipping address and totals.")
    @ApiResponse(responseCode = "404", description = "Cart not found")
    @GetMapping
    public CartResponse getCart(@Parameter(description = USER_ID_DESC, required = true) @RequestHeader("X-User-Id") String userId) {
        return cartService.getCart(userId);
    }

    @Operation(summary = "Add an item to the cart",
            description = "Adds a SKU to the cart. Prices are taken from the product service, never from the client.")
    @ApiResponse(responseCode = "201", description = "Item added; returns the updated cart")
    @ApiResponse(responseCode = "400", description = "Invalid request or SKU does not belong to the product")
    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public CartResponse addItem(@Parameter(description = USER_ID_DESC, required = true) @RequestHeader("X-User-Id") String userId,
                                @RequestBody @Valid AddItemRequest request) {
        return cartService.addItem(userId, request);
    }

    @Operation(summary = "Update a cart item", description = "Changes the quantity of an item in the cart.")
    @ApiResponse(responseCode = "400", description = "Invalid request")
    @ApiResponse(responseCode = "404", description = "Cart or item not found")
    @PutMapping("/items/{itemId}")
    public CartResponse updateItem(@Parameter(description = USER_ID_DESC, required = true) @RequestHeader("X-User-Id") String userId,
                                   @Parameter(description = "Cart item id") @PathVariable String itemId,
                                   @RequestBody @Valid UpdateItemRequest request) {
        return cartService.updateItem(userId, itemId, request);
    }

    @Operation(summary = "Remove an item from the cart", description = "Deletes one item from the cart.")
    @ApiResponse(responseCode = "204", description = "Item removed")
    @ApiResponse(responseCode = "404", description = "Cart or item not found")
    @DeleteMapping("/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeItem(@Parameter(description = USER_ID_DESC, required = true) @RequestHeader("X-User-Id") String userId,
                           @Parameter(description = "Cart item id") @PathVariable String itemId) {
        cartService.removeItem(userId, itemId);
    }

    @Operation(summary = "Clear the cart", description = "Removes all items from the cart.")
    @ApiResponse(responseCode = "204", description = "Cart cleared")
    @ApiResponse(responseCode = "404", description = "Cart not found")
    @DeleteMapping("/items")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearCart(@Parameter(description = USER_ID_DESC, required = true) @RequestHeader("X-User-Id") String userId) {
        cartService.clearCart(userId);
    }

    @Operation(summary = "Apply a voucher", description = "Applies a voucher code to the cart and recalculates totals.")
    @ApiResponse(responseCode = "400", description = "Invalid request or voucher not applicable")
    @ApiResponse(responseCode = "404", description = "Cart not found")
    @PostMapping("/apply-voucher")
    public CartResponse applyVoucher(@Parameter(description = USER_ID_DESC, required = true) @RequestHeader("X-User-Id") String userId,
                                     @RequestBody @Valid ApplyVoucherRequest request) {
        return cartService.applyVoucher(userId, request);
    }

    @Operation(summary = "Remove the voucher", description = "Removes the applied voucher from the cart.")
    @ApiResponse(responseCode = "204", description = "Voucher removed")
    @ApiResponse(responseCode = "404", description = "Cart not found")
    @DeleteMapping("/voucher")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeVoucher(@Parameter(description = USER_ID_DESC, required = true) @RequestHeader("X-User-Id") String userId) {
        cartService.removeVoucher(userId);
    }

    @Operation(summary = "Select the shipping address", description = "Sets the shipping address used to calculate shipping fees at checkout.")
    @ApiResponse(responseCode = "400", description = "Invalid request")
    @ApiResponse(responseCode = "404", description = "Cart not found")
    @PostMapping("/select-shipping-address")
    public CartResponse selectShippingAddress(@Parameter(description = USER_ID_DESC, required = true) @RequestHeader("X-User-Id") String userId,
                                              @RequestBody @Valid SelectAddressRequest request) {
        return cartService.selectShippingAddress(userId, request);
    }

    @Operation(summary = "Preview checkout", description = "Calculates the checkout totals (items, discount, shipping, VAT) without creating an order.")
    @ApiResponse(responseCode = "404", description = "Cart not found")
    @GetMapping("/preview-checkout")
    public CheckoutPreviewResponse previewCheckout(@Parameter(description = USER_ID_DESC, required = true) @RequestHeader("X-User-Id") String userId) {
        return cartService.previewCheckout(userId);
    }
}
