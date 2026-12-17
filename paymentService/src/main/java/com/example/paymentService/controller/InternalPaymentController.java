package com.example.paymentService.controller;

import com.example.paymentService.service.PaymentService;
import com.example.paymentService.service.PaymentService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Internal - Payment", description = "Service-to-service endpoints of paymentService (called by orderService and payment providers). Blocked by the API gateway.")
@RequiredArgsConstructor
public class InternalPaymentController {
    private final PaymentService paymentService;

    @Operation(summary = "Create a payment for an order", description = "Service-to-service only; blocked by the API gateway. Creates a PENDING payment. Idempotent: repeating the same Idempotency-Key returns the existing payment.")
    @ApiResponse(responseCode = "400", description = "Validation failed or Idempotency-Key header missing")
    @PostMapping("/internal/v1/payments/orders/{orderId}/create")
    public PaymentResponse createForOrder(@Parameter(description = "Order id") @PathVariable String orderId,
                                          @Parameter(description = "Unique key that makes the request safe to retry", required = true) @RequestHeader("Idempotency-Key") String idempotencyKey,
                                          @RequestBody @Valid InternalCreateRequest request) {
        return paymentService.createForOrder(orderId, idempotencyKey, request);
    }

    @Operation(summary = "Capture the payment of an order", description = "Service-to-service only; blocked by the API gateway. Marks the payment PAID and stores the gateway reference.")
    @ApiResponse(responseCode = "400", description = "Validation failed or Idempotency-Key header missing")
    @ApiResponse(responseCode = "404", description = "Payment not found for the order")
    @PostMapping("/internal/v1/payments/orders/{orderId}/capture")
    public PaymentResponse capture(@Parameter(description = "Order id") @PathVariable String orderId,
                                   @Parameter(description = "Unique key that makes the request safe to retry", required = true) @RequestHeader("Idempotency-Key") String idempotencyKey,
                                   @RequestBody @Valid InternalAmountRequest request) {
        return paymentService.capture(orderId, idempotencyKey, request);
    }

    @Operation(summary = "Cancel the payment of an order", description = "Service-to-service only; blocked by the API gateway. Marks the payment CANCELED.")
    @ApiResponse(responseCode = "404", description = "Payment not found for the order")
    @PostMapping("/internal/v1/payments/orders/{orderId}/cancel")
    public PaymentResponse cancel(@Parameter(description = "Order id") @PathVariable String orderId) {
        return paymentService.cancel(orderId);
    }

    @Operation(summary = "Refund the payment of an order", description = "Service-to-service only; blocked by the API gateway. Marks the payment REFUNDED and stores the reason.")
    @ApiResponse(responseCode = "400", description = "Validation failed or Idempotency-Key header missing")
    @ApiResponse(responseCode = "404", description = "Payment not found for the order")
    @PostMapping("/internal/v1/payments/orders/{orderId}/refund")
    public PaymentResponse refund(@Parameter(description = "Order id") @PathVariable String orderId,
                                  @Parameter(description = "Unique key that makes the request safe to retry", required = true) @RequestHeader("Idempotency-Key") String idempotencyKey,
                                  @RequestBody @Valid RefundRequest request) {
        return paymentService.refund(orderId, idempotencyKey, request);
    }

    @Operation(summary = "Payment provider webhook", description = "Service-to-service only; blocked by the API gateway. Applies a provider status update to the payment matching the gateway reference.")
    @ApiResponse(responseCode = "400", description = "Validation failed or unknown status")
    @ApiResponse(responseCode = "404", description = "Payment not found for the gateway reference")
    @PostMapping("/internal/v1/payments/webhooks/{provider}")
    public PaymentResponse webhook(@Parameter(description = "Payment provider code") @PathVariable String provider,
                                   @RequestBody @Valid WebhookRequest request) {
        return paymentService.handleWebhook(provider, request);
    }
}
