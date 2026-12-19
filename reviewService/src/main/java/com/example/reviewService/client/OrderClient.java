package com.example.reviewService.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Declarative HTTP client for OrderService, used to decide verified purchases.
 */
@FeignClient(
        name = "orderService",
        url = "${clients.order.url:http://localhost:8083}",
        fallback = OrderClientFallback.class
)
public interface OrderClient {

    @GetMapping("/internal/v1/orders/users/{userId}/purchased")
    PurchasedResponse hasPurchased(@PathVariable("userId") String userId,
                                   @RequestParam("productId") String productId);

    class PurchasedResponse {
        private boolean purchased;

        public PurchasedResponse() {
        }

        public PurchasedResponse(boolean purchased) {
            this.purchased = purchased;
        }

        public boolean isPurchased() {
            return purchased;
        }

        public void setPurchased(boolean purchased) {
            this.purchased = purchased;
        }
    }
}
