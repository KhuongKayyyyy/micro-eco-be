package com.example.orderService.service;

import com.example.orderService.client.CartClient;
import com.example.orderService.client.InventoryClient;
import com.example.orderService.client.ProductClient;
import com.example.orderService.client.ShippingClient;
import com.example.orderService.client.dto.CreateShipmentRequest;
import com.example.orderService.client.dto.ProductSnapshot;
import com.example.orderService.client.dto.RemovePurchasedRequest;
import com.example.orderService.client.dto.ReservationRequest;
import com.example.orderService.client.dto.ReservationResponse;
import com.example.orderService.client.dto.ShipmentResponse;
import com.example.orderService.entity.OrderItemRecord;
import com.example.orderService.entity.OrderRecord;
import com.example.orderService.entity.OrderStatus;
import com.example.orderService.entity.OrderTimelineEvent;
import com.example.orderService.entity.PaymentStatus;
import com.example.orderService.entity.ShippingStatus;
import com.example.orderService.repository.OrderRepository;
import com.example.shared.exception.ConflictException;
import com.example.shared.exception.ForbiddenException;
import com.example.shared.exception.InsufficientResourceException;
import com.example.shared.exception.NotFoundException;
import com.example.shared.exception.ValidationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final String INVALID_ORDER_STATE = "INVALID_ORDER_STATE";
    private static final String DEFAULT_SHIPPING_PROVIDER = "GHN";
    private static final Map<String, String> SERVICE_LEVELS = Map.of("GHN", "STANDARD", "GHTK", "ECONOMY", "VNP", "EXPRESS");
    private static final int MAX_PAGE_SIZE = 100;

    private final OrderRepository orderRepository;
    private final ProductClient productClient;
    private final InventoryClient inventoryClient;
    private final CartClient cartClient;
    private final ShippingClient shippingClient;

    public CheckoutResponse checkout(String userId, String idempotencyKey, @Valid CheckoutRequest request) {
        return orderRepository.findByIdempotencyKey(idempotencyKey)
                .map(CheckoutResponse::from)
                .orElseGet(() -> createCheckout(userId, idempotencyKey, request));
    }

    /** Plain list, newest first. */
    public List<OrderSummaryResponse> listOrders(String userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(OrderSummaryResponse::from)
                .toList();
    }

    /** Page of the same summaries, newest first. */
    public OrderPageResponse listOrdersPaged(String userId, int page, int size) {
        if (page < 0) {
            throw new ValidationException("page must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ValidationException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        Page<OrderRecord> result = orderRepository.findByUserId(userId,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return OrderPageResponse.builder()
                .content(result.getContent().stream().map(OrderSummaryResponse::from).toList())
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .build();
    }

    public OrderResponse getOrder(String userId, String orderId) {
        OrderRecord order = findOrder(orderId);
        ensureAccess(userId, order);
        return OrderResponse.from(order);
    }

    public PurchasedResponse hasPurchased(String userId, String productId) {
        return new PurchasedResponse(orderRepository.existsByUserAndStatusAndProduct(
                userId, OrderStatus.DELIVERED.name(), productId));
    }

    public void cancelOrder(String userId, String orderId) {
        OrderRecord order = findOrder(orderId);
        ensureAccess(userId, order);
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT && order.getStatus() != OrderStatus.PAID) {
            throw new ConflictException(INVALID_ORDER_STATE,
                    "Order cannot be canceled in status " + order.getStatus() + "; allowed only from PENDING_PAYMENT or PAID");
        }
        releaseReservationIfHeld(order);
        cancelShipmentQuietly(order);
        order.setStatus(OrderStatus.CANCELED);
        order.setUpdatedAt(LocalDateTime.now());
        appendTimeline(order, "CANCELED", "Order canceled by customer");
        log.info("Canceling order {} by customer {}", orderId, userId);
        orderRepository.save(order);
    }

    public void confirmReceived(String userId, String orderId) {
        OrderRecord order = findOrder(orderId);
        ensureAccess(userId, order);
        if (order.getStatus() != OrderStatus.SHIPPING) {
            throw new ConflictException(INVALID_ORDER_STATE,
                    "Receipt can be confirmed only from SHIPPING, current status is " + order.getStatus());
        }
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
        if (next == PaymentStatus.PAID && order.getStatus() == OrderStatus.CANCELED) {
            throw new ConflictException(INVALID_ORDER_STATE, "Order is canceled and cannot be marked as paid");
        }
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
        if (next == PaymentStatus.PAID && !isCod(order)) {
            createShipmentQuietly(order);
        }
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
        String provider = request.getShippingProvider() != null && !request.getShippingProvider().isBlank()
                ? request.getShippingProvider().trim().toUpperCase() : DEFAULT_SHIPPING_PROVIDER;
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
                .note(request.getNote())
                .shippingProvider(provider)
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
        OrderRecord saved;
        try {
            saved = orderRepository.save(order);
        } catch (RuntimeException e) {
            releaseQuietly(reservationId);
            throw e;
        }
        if (isCod(saved)) {
            createShipmentQuietly(saved);
            saved = orderRepository.save(saved);
        }
        clearPurchasedCartLines(userId, saved);
        return CheckoutResponse.from(saved);
    }

    private static boolean isCod(OrderRecord order) {
        return "COD".equalsIgnoreCase(order.getPaymentMethod());
    }

    /** Best effort: a shipment failure never fails the order. */
    private void createShipmentQuietly(OrderRecord order) {
        if (order.getTrackingCode() != null) {
            return;
        }
        String provider = order.getShippingProvider() != null ? order.getShippingProvider() : DEFAULT_SHIPPING_PROVIDER;
        try {
            ShipmentResponse shipment = shippingClient.createShipment(order.getId(), CreateShipmentRequest.builder()
                    .provider(provider)
                    .serviceLevel(SERVICE_LEVELS.getOrDefault(provider, "STANDARD"))
                    .shippingFee(order.getShippingFee())
                    .codAmount(isCod(order) ? order.getTotal() : BigDecimal.ZERO)
                    .build());
            if (shipment != null && shipment.getTrackingCode() != null) {
                order.setTrackingCode(shipment.getTrackingCode());
                order.setShippingProvider(shipment.getProvider() != null ? shipment.getProvider() : provider);
                order.setShippingStatus(ShippingStatus.CREATED);
                appendTimeline(order, order.getStatus().name(), "Shipment created");
            }
        } catch (RuntimeException e) {
            log.warn("Could not create shipment for order {}: {}", order.getId(), e.getMessage());
        }
    }

    private void cancelShipmentQuietly(OrderRecord order) {
        if (order.getTrackingCode() == null) {
            return;
        }
        try {
            shippingClient.cancelShipment(order.getId());
            order.setShippingStatus(ShippingStatus.CANCELED);
        } catch (RuntimeException e) {
            log.warn("Could not cancel shipment for order {}: {}", order.getId(), e.getMessage());
        }
    }

    /** Best effort: removes the purchased lines from the user's cart. */
    private void clearPurchasedCartLines(String userId, OrderRecord order) {
        try {
            cartClient.removePurchased(userId, new RemovePurchasedRequest(
                    order.getItems().stream().map(OrderItemRecord::getSku).toList()));
        } catch (RuntimeException e) {
            log.warn("Could not clear purchased lines from cart of user {} after order {}: {}",
                    userId, order.getId(), e.getMessage());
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
        String variantLabel = Stream.of(snapshot.getConfigName(), snapshot.getColor())
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.joining(" / "));
        return OrderItemRecord.builder()
                .productId(item.getProductId())
                .sku(snapshot.getSku() != null ? snapshot.getSku() : item.getSku())
                .productName(snapshot.getName())
                .thumbnail(snapshot.getThumbnail())
                .variantLabel(variantLabel.isEmpty() ? null : variantLabel)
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
            Map<String, Integer> requested = items.stream()
                    .collect(Collectors.toMap(OrderItemRecord::getSku, OrderItemRecord::getQuantity, Integer::sum));
            List<StockShortage> shortages = reservation.getItems() == null ? List.of() : reservation.getItems().stream()
                    .filter(i -> !Boolean.TRUE.equals(i.getSuccess()))
                    .map(i -> new StockShortage(i.getSku(),
                            requested.getOrDefault(i.getSku(), i.getQuantity() != null ? i.getQuantity() : 0),
                            i.getAvailableQuantity() != null ? i.getAvailableQuantity() : 0))
                    .toList();
            String failures = shortages.stream().map(StockShortage::getSku).collect(Collectors.joining(", "));
            throw new InsufficientResourceException("Insufficient stock for SKUs: " + failures, shortages);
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
        @Size(max = 500)
        private String note;
        /** Optional carrier code (GHN, GHTK, VNP); defaults to GHN. */
        private String shippingProvider;
    }

    @Data
    @AllArgsConstructor
    public static class StockShortage {
        private String sku;
        private int requested;
        private int available;
    }

    @Data
    @AllArgsConstructor
    public static class PurchasedResponse {
        private boolean purchased;
    }

    @Data
    @Builder
    public static class OrderPageResponse {
        private List<OrderSummaryResponse> content;
        private int page;
        private int size;
        private long totalElements;
        private int totalPages;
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
        private String note;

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
                    .note(order.getNote())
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
        private String note;
        private String trackingCode;
        private String shippingProvider;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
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
                    .note(order.getNote())
                    .trackingCode(order.getTrackingCode())
                    .shippingProvider(order.getShippingProvider())
                    .createdAt(order.getCreatedAt())
                    .updatedAt(order.getUpdatedAt())
                    .timeline(order.getTimeline().stream().map(OrderService::toTimelineEventResponse).toList())
                    .build();
        }
    }

    @Data
    @Builder
    public static class FirstItemResponse {
        private String productId;
        private String sku;
        private String productName;
        private String thumbnail;
    }

    @Data
    @Builder
    public static class OrderSummaryResponse {
        private String id;
        private String status;
        private BigDecimal total;
        private String paymentStatus;
        private String shippingStatus;
        private LocalDateTime createdAt;
        /** Total units across all lines. */
        private int itemCount;
        private FirstItemResponse firstItem;

        private static OrderSummaryResponse from(OrderRecord order) {
            List<OrderItemRecord> items = order.getItems() == null ? List.of() : order.getItems();
            OrderItemRecord first = items.isEmpty() ? null : items.get(0);
            return OrderSummaryResponse.builder()
                    .id(order.getId())
                    .status(order.getStatus().name())
                    .total(order.getTotal())
                    .paymentStatus(order.getPaymentStatus().name())
                    .shippingStatus(order.getShippingStatus().name())
                    .createdAt(order.getCreatedAt())
                    .itemCount(items.stream().mapToInt(i -> i.getQuantity() == null ? 0 : i.getQuantity()).sum())
                    .firstItem(first == null ? null : FirstItemResponse.builder()
                            .productId(first.getProductId())
                            .sku(first.getSku())
                            .productName(first.getProductName())
                            .thumbnail(first.getThumbnail())
                            .build())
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
