package com.example.paymentService.controller;

import com.example.paymentService.service.PaymentService;
import com.example.paymentService.service.PaymentService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Payment", description = "Payment intents and payment lookup for signed-in users. Amounts are in VND.")
@RequiredArgsConstructor
public class PaymentController {
    private final PaymentService paymentService;

    @Operation(summary = "Create a payment intent", description = "Creates a payment intent (status REQUIRES_CONFIRMATION) for an order. Idempotent: repeating the same Idempotency-Key returns the existing intent.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "400", description = "Validation failed or Idempotency-Key header missing")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @PostMapping("/api/v1/payments/intents")
    public PaymentIntentResponse createIntent(@Parameter(description = "Unique key (for example a UUID) that makes the request safe to retry", required = true) @RequestHeader("Idempotency-Key") String idempotencyKey,
                                              @RequestBody @Valid CreatePaymentIntentRequest request) {
        return paymentService.createIntent(idempotencyKey, request);
    }

    @Operation(summary = "Confirm a payment intent", description = "Confirms the intent and creates an AUTHORIZED payment.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "Payment intent not found")
    @PostMapping("/api/v1/payments/intents/{paymentIntentId}/confirm")
    public PaymentResponse confirmIntent(@Parameter(description = "Payment intent id") @PathVariable String paymentIntentId) {
        return paymentService.confirmIntent(paymentIntentId);
    }

    @Operation(summary = "Get a payment", description = "Returns a payment with its status, amount and gateway references.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "Payment not found")
    @GetMapping("/api/v1/payments/{paymentId}")
    public PaymentResponse getPayment(@Parameter(description = "Payment id") @PathVariable String paymentId) {
        return paymentService.getPayment(paymentId);
    }
}
