package com.example.orderService.client;

import com.example.orderService.client.dto.RemovePurchasedRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/** Declarative HTTP client for CartService (clears purchased lines after a successful checkout). */
@FeignClient(
        name = "cartService",
        url = "${clients.cart.url:http://localhost:8081}",
        fallbackFactory = CartClientFallbackFactory.class
)
public interface CartClient {

    @PostMapping("/internal/v1/cart/{userId}/remove-purchased")
    void removePurchased(@PathVariable("userId") String userId, @RequestBody RemovePurchasedRequest request);
}
