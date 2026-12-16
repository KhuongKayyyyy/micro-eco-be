package com.example.analyticsService.service;

import com.example.analyticsService.entity.AnalyticsEvent;
import com.example.analyticsService.entity.OrderSnapshot;
import com.example.analyticsService.entity.ProductSnapshot;
import com.example.analyticsService.repository.AnalyticsEventRepository;
import com.example.analyticsService.repository.OrderSnapshotRepository;
import com.example.analyticsService.repository.ProductSnapshotRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnalyticsService {
    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);

    private final AnalyticsEventRepository eventRepository;
    private final OrderSnapshotRepository orderSnapshotRepository;
    private final ProductSnapshotRepository productSnapshotRepository;

    public void ingestEvent(@Valid AnalyticsEventRequest request) {
        AnalyticsEvent event = AnalyticsEvent.builder()
                .id(UUID.randomUUID().toString())
                .type(request.getType())
                .entityId(request.getEntityId())
                .orderId(request.getOrderId())
                .productId(request.getProductId())
                .keyword(request.getKeyword())
                .amount(request.getAmount())
                .occurredAt(request.getOccurredAt() != null ? request.getOccurredAt() : LocalDateTime.now())
                .build();
        eventRepository.save(event);
        log.info("Ingested analytics event {}", event.getId());
    }

    public void ingestOrderSnapshot(@Valid OrderSnapshotRequest request) {
        OrderSnapshot snapshot = OrderSnapshot.builder()
                .id(request.getOrderId())
                .orderId(request.getOrderId())
                .userId(request.getUserId())
                .status(request.getStatus())
                .total(request.getTotal())
                .createdAt(request.getCreatedAt() != null ? request.getCreatedAt() : LocalDateTime.now())
                .build();
        orderSnapshotRepository.save(snapshot);
        log.info("Upserted order snapshot {}", snapshot.getOrderId());
    }

    public void ingestProductSnapshot(@Valid ProductSnapshotRequest request) {
        ProductSnapshot snapshot = ProductSnapshot.builder()
                .id(request.getProductId())
                .productId(request.getProductId())
                .name(request.getName())
                .brandName(request.getBrandName())
                .categoryName(request.getCategoryName())
                .price(request.getPrice())
                .build();
        productSnapshotRepository.save(snapshot);
        log.info("Upserted product snapshot {}", snapshot.getProductId());
    }

    public KpiOverviewResponse kpiOverview() {
        List<AnalyticsEvent> events = eventRepository.findAll();
        BigDecimal revenue = events.stream()
                .filter(event -> "PAYMENT_SUCCEEDED".equalsIgnoreCase(event.getType()) || "ORDER_PAID".equalsIgnoreCase(event.getType()))
                .map(AnalyticsEvent::getAmount)
                .filter(value -> value != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long orders = orderSnapshotRepository.count();
        long products = productSnapshotRepository.count();
        long paymentSuccess = events.stream().filter(event -> "PAYMENT_SUCCEEDED".equalsIgnoreCase(event.getType())).count();
        long checkout = events.stream().filter(event -> "ORDER_PLACED".equalsIgnoreCase(event.getType())).count();
        double conversionRate = checkout == 0 ? 0 : (paymentSuccess * 100.0 / checkout);
        return KpiOverviewResponse.builder()
                .revenue(revenue)
                .orders(orders)
                .products(products)
                .conversionRate(conversionRate)
                .build();
    }

    public RevenueResponse revenue() {
        List<AnalyticsEvent> events = eventRepository.findAll();
        Map<LocalDate, BigDecimal> byDate = events.stream()
                .filter(event -> event.getAmount() != null && event.getOccurredAt() != null)
                .collect(Collectors.groupingBy(event -> event.getOccurredAt().toLocalDate(),
                        Collectors.reducing(BigDecimal.ZERO, AnalyticsEvent::getAmount, BigDecimal::add)));
        List<RevenuePoint> points = byDate.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> RevenuePoint.builder().date(entry.getKey()).amount(entry.getValue()).build())
                .toList();
        return RevenueResponse.builder().points(points).build();
    }

    public TopProductsResponse topProducts() {
        List<AnalyticsEvent> events = eventRepository.findAll();
        Map<String, Long> counts = events.stream()
                .filter(event -> event.getProductId() != null)
                .collect(Collectors.groupingBy(AnalyticsEvent::getProductId, Collectors.counting()));
        List<TopProductItem> items = counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .map(entry -> {
                    ProductSnapshot snapshot = productSnapshotRepository.findByProductId(entry.getKey()).orElse(null);
                    return TopProductItem.builder()
                            .productId(entry.getKey())
                            .productName(snapshot != null ? snapshot.getName() : entry.getKey())
                            .orders(entry.getValue())
                            .build();
                })
                .toList();
        return TopProductsResponse.builder().items(items).build();
    }

    public ConversionFunnelResponse conversionFunnel() {
        List<AnalyticsEvent> events = eventRepository.findAll();
        long visits = events.stream().filter(event -> "VISIT".equalsIgnoreCase(event.getType())).count();
        long addToCart = events.stream().filter(event -> "ADD_TO_CART".equalsIgnoreCase(event.getType())).count();
        long checkout = events.stream().filter(event -> "ORDER_PLACED".equalsIgnoreCase(event.getType())).count();
        long paid = events.stream().filter(event -> "PAYMENT_SUCCEEDED".equalsIgnoreCase(event.getType())).count();
        return ConversionFunnelResponse.builder()
                .visits(visits)
                .addToCart(addToCart)
                .checkout(checkout)
                .paid(paid)
                .build();
    }

    public SearchKeywordsResponse searchKeywords() {
        List<AnalyticsEvent> events = eventRepository.findAll();
        Map<String, Long> keywords = events.stream()
                .filter(event -> event.getKeyword() != null)
                .collect(Collectors.groupingBy(event -> event.getKeyword().toLowerCase(), Collectors.counting()));
        List<SearchKeywordItem> items = keywords.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(20)
                .map(entry -> SearchKeywordItem.builder()
                        .keyword(entry.getKey())
                        .hits(entry.getValue())
                        .build())
                .toList();
        return SearchKeywordsResponse.builder().items(items).build();
    }

    @Data
    public static class AnalyticsEventRequest {
        @NotBlank
        private String type;
        private String entityId;
        private String orderId;
        private String productId;
        private String keyword;
        private BigDecimal amount;
        private LocalDateTime occurredAt;
    }

    @Data
    public static class OrderSnapshotRequest {
        @NotBlank
        private String orderId;
        private String userId;
        private String status;
        private BigDecimal total;
        private LocalDateTime createdAt;
    }

    @Data
    public static class ProductSnapshotRequest {
        @NotBlank
        private String productId;
        private String name;
        private String brandName;
        private String categoryName;
        private BigDecimal price;
    }

    @Data
    @Builder
    public static class KpiOverviewResponse {
        private BigDecimal revenue;
        private long orders;
        private long products;
        private double conversionRate;
    }

    @Data
    @Builder
    public static class RevenueResponse {
        private List<RevenuePoint> points;
    }

    @Data
    @Builder
    public static class RevenuePoint {
        private LocalDate date;
        private BigDecimal amount;
    }

    @Data
    @Builder
    public static class TopProductsResponse {
        private List<TopProductItem> items;
    }

    @Data
    @Builder
    public static class TopProductItem {
        private String productId;
        private String productName;
        private Long orders;
    }

    @Data
    @Builder
    public static class ConversionFunnelResponse {
        private long visits;
        private long addToCart;
        private long checkout;
        private long paid;
    }

    @Data
    @Builder
    public static class SearchKeywordsResponse {
        private List<SearchKeywordItem> items;
    }

    @Data
    @Builder
    public static class SearchKeywordItem {
        private String keyword;
        private Long hits;
    }
}
