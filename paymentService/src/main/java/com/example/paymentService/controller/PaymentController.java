package com.example.paymentService.controller;

import com.example.paymentService.service.PaymentService;
import com.example.paymentService.service.PaymentService.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class PaymentController {
    private final PaymentService paymentService;

    @PostMapping("/api/v1/payments/intents")
    public PaymentIntentResponse createIntent(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                              @RequestBody @Valid CreatePaymentIntentRequest request) {
        return paymentService.createIntent(idempotencyKey, request);
    }

    @PostMapping("/api/v1/payments/intents/{paymentIntentId}/confirm")
    public PaymentResponse confirmIntent(@PathVariable String paymentIntentId) {
        return paymentService.confirmIntent(paymentIntentId);
    }

    @GetMapping("/api/v1/payments/{paymentId}")
    public PaymentResponse getPayment(@PathVariable String paymentId) {
        return paymentService.getPayment(paymentId);
    }

    @PostMapping("/internal/v1/payments/orders/{orderId}/create")
    public PaymentResponse createForOrder(@PathVariable String orderId,
                                          @RequestHeader("Idempotency-Key") String idempotencyKey,
                                          @RequestBody @Valid InternalCreateRequest request) {
        return paymentService.createForOrder(orderId, idempotencyKey, request);
    }

    @PostMapping("/internal/v1/payments/orders/{orderId}/capture")
    public PaymentResponse capture(@PathVariable String orderId,
                                   @RequestHeader("Idempotency-Key") String idempotencyKey,
                                   @RequestBody @Valid InternalAmountRequest request) {
        return paymentService.capture(orderId, idempotencyKey, request);
    }

    @PostMapping("/internal/v1/payments/orders/{orderId}/cancel")
    public PaymentResponse cancel(@PathVariable String orderId) {
        return paymentService.cancel(orderId);
    }

    @PostMapping("/internal/v1/payments/orders/{orderId}/refund")
    public PaymentResponse refund(@PathVariable String orderId,
                                  @RequestHeader("Idempotency-Key") String idempotencyKey,
                                  @RequestBody @Valid RefundRequest request) {
        return paymentService.refund(orderId, idempotencyKey, request);
    }

    @PostMapping("/internal/v1/payments/webhooks/{provider}")
    public PaymentResponse webhook(@PathVariable String provider,
                                   @RequestBody @Valid WebhookRequest request) {
        return paymentService.handleWebhook(provider, request);
    }
}
