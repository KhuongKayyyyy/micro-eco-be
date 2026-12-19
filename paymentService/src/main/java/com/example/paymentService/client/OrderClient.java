package com.example.paymentService.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/** Declarative HTTP client for OrderService (propagates the payment result to the order). */
@FeignClient(
        name = "orderService",
        url = "${clients.order.url:http://localhost:8083}",
        fallbackFactory = OrderClientFallbackFactory.class
)
public interface OrderClient {

    // POST instead of PATCH: the default Feign HTTP client (HttpURLConnection) cannot send PATCH.
    @PostMapping("/internal/v1/orders/{orderId}/payment-status")
    void updatePaymentStatus(@PathVariable("orderId") String orderId, @RequestBody PaymentStatusUpdate request);

    record PaymentStatusUpdate(String paymentStatus) {
    }
}
