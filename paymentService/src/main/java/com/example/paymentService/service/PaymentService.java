package com.example.paymentService.service;

import com.example.paymentService.client.OrderClient;
import com.example.paymentService.entity.PaymentIntentRecord;
import com.example.paymentService.entity.PaymentIntentStatus;
import com.example.paymentService.entity.PaymentRecord;
import com.example.paymentService.entity.PaymentStatus;
import com.example.paymentService.repository.PaymentIntentRepository;
import com.example.paymentService.repository.PaymentRepository;
import com.example.shared.exception.ConflictException;
import com.example.shared.exception.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentIntentRepository paymentIntentRepository;
    private final PaymentRepository paymentRepository;
    private final OrderClient orderClient;

    public PaymentIntentResponse createIntent(String idempotencyKey, @Valid CreatePaymentIntentRequest request) {
        return paymentIntentRepository.findByIdempotencyKey(idempotencyKey)
                .map(PaymentIntentResponse::from)
                .orElseGet(() -> createPaymentIntent(idempotencyKey, request));
    }

    public PaymentResponse confirmIntent(String paymentIntentId) {
        PaymentIntentRecord intent = findIntent(paymentIntentId);
        if (intent.getStatus() == PaymentIntentStatus.CANCELED) {
            throw new ConflictException("Payment intent " + paymentIntentId + " was canceled");
        }
        PaymentRecord payment;
        if (intent.getStatus() == PaymentIntentStatus.CONFIRMED) {
            payment = findByOrderId(intent.getOrderId());
        } else {
            try {
                intent.setStatus(PaymentIntentStatus.CONFIRMED);
                intent.setUpdatedAt(LocalDateTime.now());
                paymentIntentRepository.save(intent);
                payment = createPaymentFromIntent(intent);
                payment.setStatus(PaymentStatus.PAID);
                payment = paymentRepository.save(payment);
            } catch (RuntimeException e) {
                log.error("Payment intent {} could not be processed: {}", paymentIntentId, e.getMessage());
                notifyOrderQuietly(intent.getOrderId(), "FAILED");
                throw e;
            }
        }
        log.info("Confirmed payment intent {} with payment {}", paymentIntentId, payment.getId());
        // A failure here surfaces as 502; retrying the confirm is safe because it is idempotent
        orderClient.updatePaymentStatus(intent.getOrderId(), new OrderClient.PaymentStatusUpdate("PAID"));
        return PaymentResponse.from(payment);
    }

    private void notifyOrderQuietly(String orderId, String status) {
        try {
            orderClient.updatePaymentStatus(orderId, new OrderClient.PaymentStatusUpdate(status));
        } catch (RuntimeException e) {
            log.warn("Could not notify order {} about payment status {}: {}", orderId, status, e.getMessage());
        }
    }

    public PaymentResponse getPayment(String paymentId) {
        return PaymentResponse.from(findPayment(paymentId));
    }

    public PaymentResponse createForOrder(String orderId, String idempotencyKey, @Valid InternalCreateRequest request) {
        return paymentRepository.findByIdempotencyKeysContaining(idempotencyKey)
                .map(PaymentResponse::from)
                .orElseGet(() -> createOrderPayment(orderId, idempotencyKey, request));
    }

    public PaymentResponse capture(String orderId, String idempotencyKey, @Valid InternalAmountRequest request) {
        PaymentRecord payment = findByOrderId(orderId);
        payment.setStatus(PaymentStatus.PAID);
        payment.setGatewayReference(request.getGatewayReference());
        addIdempotencyKey(payment, idempotencyKey);
        payment.setUpdatedAt(LocalDateTime.now());
        log.info("Capturing payment {} for order {}", payment.getId(), orderId);
        return PaymentResponse.from(paymentRepository.save(payment));
    }

    public PaymentResponse cancel(String orderId) {
        PaymentRecord payment = findByOrderId(orderId);
        payment.setStatus(PaymentStatus.CANCELED);
        payment.setUpdatedAt(LocalDateTime.now());
        log.info("Canceling payment {} for order {}", payment.getId(), orderId);
        return PaymentResponse.from(paymentRepository.save(payment));
    }

    public PaymentResponse refund(String orderId, String idempotencyKey, @Valid RefundRequest request) {
        PaymentRecord payment = findByOrderId(orderId);
        payment.setStatus(PaymentStatus.REFUNDED);
        payment.setRefundReason(request.getReason());
        addIdempotencyKey(payment, idempotencyKey);
        payment.setUpdatedAt(LocalDateTime.now());
        log.info("Refunding payment {} for order {}", payment.getId(), orderId);
        return PaymentResponse.from(paymentRepository.save(payment));
    }

    public PaymentResponse handleWebhook(String provider, @Valid WebhookRequest request) {
        PaymentRecord payment = findByGatewayReference(request.getGatewayReference());
        payment.setStatus(PaymentStatus.valueOf(request.getStatus().toUpperCase()));
        payment.setUpdatedAt(LocalDateTime.now());
        payment.setWebhookProvider(provider);
        log.info("Applying {} webhook to payment {}", provider, payment.getId());
        return PaymentResponse.from(paymentRepository.save(payment));
    }

    private PaymentIntentResponse createPaymentIntent(String idempotencyKey, CreatePaymentIntentRequest request) {
        PaymentIntentRecord intent = PaymentIntentRecord.builder()
                .id(UUID.randomUUID().toString())
                .orderId(request.getOrderId())
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .provider(request.getProvider())
                .status(PaymentIntentStatus.REQUIRES_CONFIRMATION)
                .idempotencyKey(idempotencyKey)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        log.info("Creating payment intent {} for order {}", intent.getId(), intent.getOrderId());
        return PaymentIntentResponse.from(paymentIntentRepository.save(intent));
    }

    private PaymentResponse createOrderPayment(String orderId, String idempotencyKey, InternalCreateRequest request) {
        PaymentRecord payment = PaymentRecord.builder()
                .id(UUID.randomUUID().toString())
                .orderId(orderId)
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .provider(request.getProvider())
                .status(PaymentStatus.PENDING)
                .transactionId(UUID.randomUUID().toString())
                .idempotencyKeys(new ArrayList<>(List.of(idempotencyKey)))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        log.info("Creating payment {} for order {}", payment.getId(), orderId);
        return PaymentResponse.from(paymentRepository.save(payment));
    }

    private PaymentIntentRecord findIntent(String id) {
        return paymentIntentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Payment intent", id));
    }

    private PaymentRecord findPayment(String id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Payment", id));
    }

    private PaymentRecord findByOrderId(String orderId) {
        return paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new NotFoundException("Payment not found"));
    }

    private PaymentRecord findByGatewayReference(String gatewayReference) {
        return paymentRepository.findByGatewayReference(gatewayReference)
                .orElseThrow(() -> new NotFoundException("Payment not found"));
    }

    private void addIdempotencyKey(PaymentRecord payment, String idempotencyKey) {
        if (idempotencyKey == null) {
            return;
        }
        if (payment.getIdempotencyKeys() == null) {
            payment.setIdempotencyKeys(new ArrayList<>());
        }
        if (!payment.getIdempotencyKeys().contains(idempotencyKey)) {
            payment.getIdempotencyKeys().add(idempotencyKey);
        }
    }

    private PaymentRecord createPaymentFromIntent(PaymentIntentRecord intent) {
        return PaymentRecord.builder()
                .id(UUID.randomUUID().toString())
                .orderId(intent.getOrderId())
                .amount(intent.getAmount())
                .currency(intent.getCurrency())
                .provider(intent.getProvider())
                .status(PaymentStatus.AUTHORIZED)
                .transactionId(UUID.randomUUID().toString())
                .gatewayReference("GATEWAY-" + UUID.randomUUID())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Data
    public static class CreatePaymentIntentRequest {
        @NotBlank
        private String orderId;
        @NotNull
        private BigDecimal amount;
        @NotBlank
        private String currency;
        @NotBlank
        private String provider;
    }

    @Data
    public static class InternalCreateRequest {
        @NotNull
        private BigDecimal amount;
        @NotBlank
        private String currency;
        @NotBlank
        private String provider;
    }

    @Data
    public static class InternalAmountRequest {
        private String gatewayReference;
    }

    @Data
    public static class RefundRequest {
        @NotBlank
        private String reason;
    }

    @Data
    public static class WebhookRequest {
        @NotBlank
        private String gatewayReference;
        @NotBlank
        private String status;
        private String note;
    }

    @Data
    @Builder
    public static class PaymentIntentResponse {
        private String paymentIntentId;
        private String orderId;
        private BigDecimal amount;
        private String currency;
        private String provider;
        private String status;
        private LocalDateTime createdAt;

        private static PaymentIntentResponse from(PaymentIntentRecord intent) {
            return PaymentIntentResponse.builder()
                    .paymentIntentId(intent.getId())
                    .orderId(intent.getOrderId())
                    .amount(intent.getAmount())
                    .currency(intent.getCurrency())
                    .provider(intent.getProvider())
                    .status(intent.getStatus().name())
                    .createdAt(intent.getCreatedAt())
                    .build();
        }
    }

    @Data
    @Builder
    public static class PaymentResponse {
        private String paymentId;
        private String orderId;
        private BigDecimal amount;
        private String currency;
        private String provider;
        private String status;
        private String transactionId;
        private String gatewayReference;
        private String refundReason;
        private LocalDateTime createdAt;

        private static PaymentResponse from(PaymentRecord payment) {
            return PaymentResponse.builder()
                    .paymentId(payment.getId())
                    .orderId(payment.getOrderId())
                    .amount(payment.getAmount())
                    .currency(payment.getCurrency())
                    .provider(payment.getProvider())
                    .status(payment.getStatus().name())
                    .transactionId(payment.getTransactionId())
                    .gatewayReference(payment.getGatewayReference())
                    .refundReason(payment.getRefundReason())
                    .createdAt(payment.getCreatedAt())
                    .build();
        }
    }
}
