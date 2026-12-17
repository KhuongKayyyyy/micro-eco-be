package com.example.orderService.service;

import com.example.orderService.client.InventoryClient;
import com.example.orderService.client.ProductClient;
import com.example.orderService.client.dto.ProductSnapshot;
import com.example.orderService.client.dto.ReservationRequest;
import com.example.orderService.client.dto.ReservationResponse;
import com.example.orderService.entity.OrderItemRecord;
import com.example.orderService.entity.OrderRecord;
import com.example.orderService.entity.OrderStatus;
import com.example.orderService.entity.OrderTimelineEvent;
import com.example.orderService.entity.PaymentStatus;
import com.example.orderService.entity.ShippingStatus;
import com.example.orderService.repository.OrderRepository;
import com.example.shared.exception.ForbiddenException;
import com.example.shared.exception.InsufficientResourceException;
import com.example.shared.exception.NotFoundException;
import com.example.shared.exception.ValidationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final ProductClient productClient;
    private final InventoryClient inventoryClient;

    public CheckoutResponse checkout(String userId, String idempotencyKey, @Valid CheckoutRequest request) {
        return orderRepository.findByIdempotencyKey(idempotencyKey)
                .map(CheckoutResponse::from)
                .orElseGet(() -> createCheckout(userId, idempotencyKey, request));
    }

    public List<OrderSummaryResponse> listOrders(String userId) {
        return orderRepository.findByUserId(userId).stream()
                .map(OrderSummaryResponse::from)
                .toList();
    }

    public OrderResponse getOrder(String userId, String orderId) {
        OrderRecord order = findOrder(orderId);
        ensureAccess(userId, order);
        return OrderResponse.from(order);
    }

    public void cancelOrder(String userId, String orderId) {
        OrderRecord order = findOrder(orderId);
        ensureAccess(userId, order);
        if (order.getStatus() != OrderStatus.CANCELED) {
            releaseReservationIfHeld(order);
        }
        order.setStatus(OrderStatus.CANCELED);
        order.setUpdatedAt(LocalDateTime.now());
        appendTimeline(order, "CANCELED", "Order canceled by customer");
        log.info("Canceling order {} by customer {}", orderId, userId);
        orderRepository.save(order);
    }

    public void confirmReceived(String userId, String orderId) {
        OrderRecord order = findOrder(orderId);
        ensureAccess(userId, order);
        order.setStatus(OrderStatus.DELIVERED);
        order.setShippingStatus(ShippingStatus.DELIVERED);
        order.setUpdatedAt(LocalDateTime.now());
        appendTimeline(order, "DELIVERED", "Order confirmed as received");
        log.info("Confirming receipt for order {} by customer {}", orderId, userId);
        orderRepository.save(order);
    }

    public OrderTimelineResponse timeline(String userId, String orderId) {
        OrderRecord order = findOrder(orderId);
        ensureAccess(userId, order);
        return OrderTimelineResponse.builder()
                .orderId(order.getId())
                .events(order.getTimeline().stream()
                        .map(OrderService::toTimelineEventResponse)
                        .toList())
                .build();
    }

    public List<OrderSummaryResponse> listAdminOrders() {
        return orderRepository.findAll().stream().map(OrderSummaryResponse::from).toList();
    }

    public OrderResponse updateAdminStatus(String orderId, @Valid UpdateOrderStatusRequest request) {
        OrderRecord order = findOrder(orderId);
        OrderStatus newStatus = OrderStatus.valueOf(request.getStatus().toUpperCase());
        if (newStatus == OrderStatus.CANCELED && order.getStatus() != OrderStatus.CANCELED) {
            releaseReservationIfHeld(order);
        }
        order.setStatus(newStatus);
        order.setUpdatedAt(LocalDateTime.now());
        appendTimeline(order, order.getStatus().name(), "Status updated by admin");
        log.info("Updating order {} status to {}", orderId, order.getStatus());
        return OrderResponse.from(orderRepository.save(order));
    }

    public OrderResponse manualRefund(String orderId, @Valid ManualRefundRequest request) {
        OrderRecord order = findOrder(orderId);
        order.setStatus(OrderStatus.REFUNDED);
        order.setPaymentStatus(PaymentStatus.REFUNDED);
        order.setUpdatedAt(LocalDateTime.now());
        appendTimeline(order, "REFUNDED", request.getReason());
        log.info("Recording manual refund for order {}", orderId);
        return OrderResponse.from(orderRepository.save(order));
    }

    public OrderSnapshotResponse snapshot(String orderId) {
        return OrderSnapshotResponse.from(findOrder(orderId));
    }

    public OrderResponse updatePaymentStatus(String orderId, @Valid PaymentStatusUpdateRequest request) {
        OrderRecord order = findOrder(orderId);
        PaymentStatus previous = order.getPaymentStatus();
        PaymentStatus next = PaymentStatus.valueOf(request.getPaymentStatus().toUpperCase());
        if (next == PaymentStatus.PAID && previous != PaymentStatus.PAID && order.getReservationId() != null) {
            inventoryClient.confirm(order.getReservationId());
        }
        order.setPaymentStatus(next);
        if (order.getPaymentStatus() == PaymentStatus.PAID && order.getStatus() == OrderStatus.PENDING_PAYMENT) {
            order.setStatus(OrderStatus.PAID);
        }
        order.setUpdatedAt(LocalDateTime.now());
        appendTimeline(order, order.getStatus().name(), "Payment status updated");
        log.info("Updating payment status for order {} to {}", orderId, order.getPaymentStatus());
        return OrderResponse.from(orderRepository.save(order));
    }

    public OrderResponse updateShippingStatus(String orderId, @Valid ShippingStatusUpdateRequest request) {
        OrderRecord order = findOrder(orderId);
        order.setShippingStatus(ShippingStatus.valueOf(request.getShippingStatus().toUpperCase()));
        if (order.getShippingStatus() == ShippingStatus.DELIVERED) {
            order.setStatus(OrderStatus.DELIVERED);
        } else if (order.getShippingStatus() == ShippingStatus.SHIPPING) {
            order.setStatus(OrderStatus.SHIPPING);
        } else if (order.getShippingStatus() == ShippingStatus.PACKING) {
            order.setStatus(OrderStatus.PACKING);
        }
        order.setUpdatedAt(LocalDateTime.now());
        appendTimeline(order, order.getStatus().name(), "Shipping status updated");
        log.info("Updating shipping status for order {} to {}", orderId, order.getShippingStatus());
        return OrderResponse.from(orderRepository.save(order));
    }

    private CheckoutResponse createCheckout(String userId, String idempotencyKey, CheckoutRequest request) {
        Set<String> seenSkus = new HashSet<>();
        List<OrderItemRecord> items = new ArrayList<>();
        for (CheckoutItemRequest item : request.getItems()) {
            if (!seenSkus.add(item.getSku())) {
                throw new ValidationException("Duplicate SKU in checkout items: " + item.getSku());
            }
            items.add(toOrderItem(item));
        }
        BigDecimal subtotal = items.stream()
                .map(OrderItemRecord::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal shippingFee = request.getShippingFee() != null ? request.getShippingFee() : BigDecimal.valueOf(30000);
        BigDecimal discount = request.getDiscount() != null ? request.getDiscount() : BigDecimal.ZERO;

        String orderId = UUID.randomUUID().toString();
        String reservationId = reserveStock(orderId, items);

        OrderRecord order = OrderRecord.builder()
                .id(orderId)
                .userId(userId)
                .items(items)
                .subtotal(subtotal)
                .shippingFee(shippingFee)
                .discount(discount)
                .total(subtotal.add(shippingFee).subtract(discount))
                .shippingAddressId(request.getShippingAddressId())
                .paymentMethod(request.getPaymentMethod())
                .status(OrderStatus.PENDING_PAYMENT)
                .paymentStatus(PaymentStatus.PENDING)
                .shippingStatus(ShippingStatus.NOT_CREATED)
                .idempotencyKey(idempotencyKey)
                .reservationId(reservationId)
                .timeline(new ArrayList<>())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        appendTimeline(order, "PENDING_PAYMENT", "Checkout created");
        log.info("Creating checkout order {} for user {}", order.getId(), userId);
        try {
            return CheckoutResponse.from(orderRepository.save(order));
        } catch (RuntimeException e) {
            releaseQuietly(reservationId);
            throw e;
        }
    }

    /** Builds an order line from the product snapshot; any client supplied price or name is ignored. */
    private OrderItemRecord toOrderItem(CheckoutItemRequest item) {
        ProductSnapshot snapshot = productClient.getSkuSnapshot(item.getSku());
        if (snapshot.getProductId() != null && !snapshot.getProductId().equals(item.getProductId())) {
            throw new ValidationException("SKU " + item.getSku() + " does not belong to product " + item.getProductId());
        }
        if (snapshot.getSalePrice() == null) {
            throw new ValidationException("SKU " + item.getSku() + " has no price");
        }
        return OrderItemRecord.builder()
                .productId(item.getProductId())
                .sku(snapshot.getSku() != null ? snapshot.getSku() : item.getSku())
                .productName(snapshot.getName())
                .quantity(item.getQuantity())
                .unitPrice(snapshot.getSalePrice())
                .lineTotal(snapshot.getSalePrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .build();
    }

    private String reserveStock(String orderId, List<OrderItemRecord> items) {
        ReservationResponse reservation = inventoryClient.reserve(ReservationRequest.builder()
                .orderId(orderId)
                .items(items.stream()
                        .map(i -> ReservationRequest.Item.builder()
                                .sku(i.getSku())
                                .productId(i.getProductId())
                                .quantity(i.getQuantity())
                                .build())
                        .toList())
                .build());
        if (!"SUCCESS".equals(reservation.getStatus())) {
            // PARTIAL_FAILURE keeps the successful lines reserved, so give them back
            releaseQuietly(reservation.getReservationId());
            String failures = reservation.getItems() == null ? "" : reservation.getItems().stream()
                    .filter(i -> !Boolean.TRUE.equals(i.getSuccess()))
                    .map(i -> i.getSku() + " (" + i.getFailureReason() + ")")
                    .collect(Collectors.joining(", "));
            throw new InsufficientResourceException("Insufficient stock for SKUs: " + failures);
        }
        return reservation.getReservationId();
    }

    private void releaseQuietly(String reservationId) {
        if (reservationId == null) {
            return;
        }
        try {
            inventoryClient.release(reservationId);
        } catch (RuntimeException e) {
            log.warn("Could not release reservation {}: {}", reservationId, e.getMessage());
        }
    }

    private void releaseReservationIfHeld(OrderRecord order) {
        if (order.getReservationId() != null && order.getPaymentStatus() != PaymentStatus.PAID) {
            inventoryClient.release(order.getReservationId());
        }
    }

    private OrderRecord findOrder(String orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Order", orderId));
    }

    private void ensureAccess(String userId, OrderRecord order) {
        if (!order.getUserId().equals(userId)) {
            throw new ForbiddenException("Access denied");
        }
    }

    private void appendTimeline(OrderRecord order, String status, String message) {
        order.getTimeline().add(OrderTimelineEvent.builder()
                .status(status)
                .message(message)
                .at(LocalDateTime.now())
                .build());
    }

    private static TimelineEventResponse toTimelineEventResponse(OrderTimelineEvent event) {
        return TimelineEventResponse.builder()
                .status(event.getStatus())
                .message(event.getMessage())
                .at(event.getAt())
                .build();
    }

    @Data
    public static class CheckoutRequest {
        @NotNull
        private List<@Valid CheckoutItemRequest> items;
        @NotBlank
        private String shippingAddressId;
        private String paymentMethod;
        private BigDecimal shippingFee;
        private BigDecimal discount;
    }

    @Data
    public static class CheckoutItemRequest {
        @NotBlank
        private String productId;
        @NotBlank
        private String sku;
        /** Deprecated and ignored: the name comes from ProductService. */
        @Deprecated
        private String productName;
        @NotNull
        @Min(1)
        private Integer quantity;
        /** Deprecated and ignored: the price comes from ProductService. Kept so existing clients still deserialize. */
        @Deprecated
        private BigDecimal unitPrice;
    }

    @Data
    @Builder
    public static class CheckoutResponse {
        private String orderId;
        private String status;
        private BigDecimal total;
        private BigDecimal subtotal;
        private BigDecimal shippingFee;
        private BigDecimal discount;
        private String paymentStatus;
        private String shippingStatus;

        private static CheckoutResponse from(OrderRecord order) {
            return CheckoutResponse.builder()
                    .orderId(order.getId())
                    .status(order.getStatus().name())
                    .total(order.getTotal())
                    .subtotal(order.getSubtotal())
                    .shippingFee(order.getShippingFee())
                    .discount(order.getDiscount())
                    .paymentStatus(order.getPaymentStatus().name())
                    .shippingStatus(order.getShippingStatus().name())
                    .build();
        }
    }

    @Data
    @Builder
    public static class OrderResponse {
        private String id;
        private String userId;
        private List<OrderItemRecord> items;
        private BigDecimal subtotal;
        private BigDecimal shippingFee;
        private BigDecimal discount;
        private BigDecimal total;
        private String shippingAddressId;
        private String paymentMethod;
        private String status;
        private String paymentStatus;
        private String shippingStatus;
        private List<TimelineEventResponse> timeline;

        private static OrderResponse from(OrderRecord order) {
            return OrderResponse.builder()
                    .id(order.getId())
                    .userId(order.getUserId())
                    .items(order.getItems())
                    .subtotal(order.getSubtotal())
                    .shippingFee(order.getShippingFee())
                    .discount(order.getDiscount())
                    .total(order.getTotal())
                    .shippingAddressId(order.getShippingAddressId())
                    .paymentMethod(order.getPaymentMethod())
                    .status(order.getStatus().name())
                    .paymentStatus(order.getPaymentStatus().name())
                    .shippingStatus(order.getShippingStatus().name())
                    .timeline(order.getTimeline().stream().map(OrderService::toTimelineEventResponse).toList())
                    .build();
        }
    }

    @Data
    @Builder
    public static class OrderSummaryResponse {
        private String id;
        private String status;
        private BigDecimal total;
        private String paymentStatus;
        private String shippingStatus;

        private static OrderSummaryResponse from(OrderRecord order) {
            return OrderSummaryResponse.builder()
                    .id(order.getId())
                    .status(order.getStatus().name())
                    .total(order.getTotal())
                    .paymentStatus(order.getPaymentStatus().name())
                    .shippingStatus(order.getShippingStatus().name())
                    .build();
        }
    }

    @Data
    @Builder
    public static class TimelineEventResponse {
        private String status;
        private String message;
        private LocalDateTime at;
    }

    @Data
    @Builder
    public static class OrderTimelineResponse {
        private String orderId;
        private List<TimelineEventResponse> events;
    }

    @Data
    public static class UpdateOrderStatusRequest {
        @NotBlank
        private String status;
    }

    @Data
    public static class ManualRefundRequest {
        @NotBlank
        private String reason;
    }

    @Data
    public static class PaymentStatusUpdateRequest {
        @NotBlank
        private String paymentStatus;
    }

    @Data
    public static class ShippingStatusUpdateRequest {
        @NotBlank
        private String shippingStatus;
    }

    @Data
    @Builder
    public static class OrderSnapshotResponse {
        private String orderId;
        private String userId;
        private String status;
        private String paymentStatus;
        private String shippingStatus;
        private BigDecimal total;
        private List<OrderItemRecord> items;

        private static OrderSnapshotResponse from(OrderRecord order) {
            return OrderSnapshotResponse.builder()
                    .orderId(order.getId())
                    .userId(order.getUserId())
                    .status(order.getStatus().name())
                    .paymentStatus(order.getPaymentStatus().name())
                    .shippingStatus(order.getShippingStatus().name())
                    .total(order.getTotal())
                    .items(order.getItems())
                    .build();
        }
    }
}
