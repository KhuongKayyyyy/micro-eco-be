package com.example.orderService.controller;

import com.example.orderService.service.OrderService;
import com.example.orderService.service.OrderService.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;

    @PostMapping("/api/v1/orders/checkout")
    public CheckoutResponse checkout(@RequestHeader("X-User-Id") String userId,
                                     @RequestHeader("Idempotency-Key") String idempotencyKey,
                                     @RequestBody @Valid CheckoutRequest request) {
        return orderService.checkout(userId, idempotencyKey, request);
    }

    @GetMapping("/api/v1/orders")
    public List<OrderSummaryResponse> listOrders(@RequestHeader("X-User-Id") String userId) {
        return orderService.listOrders(userId);
    }

    @GetMapping("/api/v1/orders/{orderId}")
    public OrderResponse getOrder(@RequestHeader("X-User-Id") String userId,
                                 @PathVariable String orderId) {
        return orderService.getOrder(userId, orderId);
    }

    @PostMapping("/api/v1/orders/{orderId}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelOrder(@RequestHeader("X-User-Id") String userId,
                            @PathVariable String orderId) {
        orderService.cancelOrder(userId, orderId);
    }

    @PostMapping("/api/v1/orders/{orderId}/confirm-received")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmReceived(@RequestHeader("X-User-Id") String userId,
                                @PathVariable String orderId) {
        orderService.confirmReceived(userId, orderId);
    }

    @GetMapping("/api/v1/orders/{orderId}/timeline")
    public OrderTimelineResponse timeline(@RequestHeader("X-User-Id") String userId,
                                          @PathVariable String orderId) {
        return orderService.timeline(userId, orderId);
    }

    @GetMapping("/api/v1/admin/orders")
    public List<OrderSummaryResponse> listAdminOrders() {
        return orderService.listAdminOrders();
    }

    @PatchMapping("/api/v1/admin/orders/{orderId}/status")
    public OrderResponse updateAdminStatus(@PathVariable String orderId,
                                           @RequestBody @Valid UpdateOrderStatusRequest request) {
        return orderService.updateAdminStatus(orderId, request);
    }

    @PostMapping("/api/v1/admin/orders/{orderId}/manual-refund")
    public OrderResponse manualRefund(@PathVariable String orderId,
                                      @RequestBody @Valid ManualRefundRequest request) {
        return orderService.manualRefund(orderId, request);
    }

    @GetMapping("/internal/v1/orders/{orderId}/snapshot")
    public OrderSnapshotResponse snapshot(@PathVariable String orderId) {
        return orderService.snapshot(orderId);
    }

    @PatchMapping("/internal/v1/orders/{orderId}/payment-status")
    public OrderResponse updatePaymentStatus(@PathVariable String orderId,
                                             @RequestBody @Valid PaymentStatusUpdateRequest request) {
        return orderService.updatePaymentStatus(orderId, request);
    }

    @PatchMapping("/internal/v1/orders/{orderId}/shipping-status")
    public OrderResponse updateShippingStatus(@PathVariable String orderId,
                                              @RequestBody @Valid ShippingStatusUpdateRequest request) {
        return orderService.updateShippingStatus(orderId, request);
    }
}
