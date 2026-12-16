package com.example.cartService.controller;

import com.example.cartService.dto.*;
import com.example.cartService.service.CartService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/guest-cart")
@RequiredArgsConstructor
public class GuestCartController {
    private final CartService cartService;

    @GetMapping("/{cartToken}")
    public CartResponse getGuestCart(@PathVariable String cartToken) {
        return cartService.getGuestCart(cartToken);
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public CartResponse addItem(@RequestHeader("X-Cart-Token") String cartToken,
                                @RequestBody @Valid AddItemRequest request) {
        return cartService.addItemToGuestCart(cartToken, request);
    }

    @PostMapping("/merge-to-user")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void mergeToUser(@RequestHeader("X-Cart-Token") String cartToken,
                            @RequestHeader("X-User-Id") String userId) {
        cartService.mergeGuestCartToUser(cartToken, userId);
    }
}
