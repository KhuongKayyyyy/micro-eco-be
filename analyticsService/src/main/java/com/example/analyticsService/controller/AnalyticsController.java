package com.example.analyticsService.controller;

import com.example.analyticsService.service.AnalyticsService;
import com.example.analyticsService.service.AnalyticsService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Analytics", description = "Admin dashboards: KPIs, revenue, top products, funnel and search keywords. ADMIN role required. Ingestion endpoints are internal (service-to-service only, blocked by the API gateway).")
@RequiredArgsConstructor
public class AnalyticsController {
    private final AnalyticsService analyticsService;

    @Tag(name = "Internal - Analytics", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Ingest an analytics event", description = "Service-to-service only, blocked by the API gateway. Records a tracking event (visit, add to cart, checkout, payment, search...).")
    @ApiResponse(responseCode = "400", description = "Validation failed (type is required)")
    @PostMapping("/internal/v1/analytics/events")
    public void ingestEvent(@RequestBody @Valid AnalyticsEventRequest request) {
        analyticsService.ingestEvent(request);
    }

    @Tag(name = "Internal - Analytics", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Ingest an order snapshot", description = "Service-to-service only, blocked by the API gateway. Stores the latest state of an order for reporting.")
    @ApiResponse(responseCode = "400", description = "Validation failed (orderId is required)")
    @PostMapping("/internal/v1/analytics/orders/snapshot")
    public void ingestOrderSnapshot(@RequestBody @Valid OrderSnapshotRequest request) {
        analyticsService.ingestOrderSnapshot(request);
    }

    @Tag(name = "Internal - Analytics", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Ingest a product snapshot", description = "Service-to-service only, blocked by the API gateway. Stores the latest product data for reporting.")
    @ApiResponse(responseCode = "400", description = "Validation failed (productId is required)")
    @PostMapping("/internal/v1/analytics/products/snapshot")
    public void ingestProductSnapshot(@RequestBody @Valid ProductSnapshotRequest request) {
        analyticsService.ingestProductSnapshot(request);
    }

    @Operation(summary = "KPI overview (admin)", description = "ADMIN role required. Total revenue, orders, products and conversion rate.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @GetMapping("/api/v1/admin/analytics/kpi-overview")
    public KpiOverviewResponse kpiOverview() {
        return analyticsService.kpiOverview();
    }

    @Operation(summary = "Revenue report (admin)", description = "ADMIN role required. Revenue over time.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @GetMapping("/api/v1/admin/analytics/revenue")
    public RevenueResponse revenue() {
        return analyticsService.revenue();
    }

    @Operation(summary = "Top products (admin)", description = "ADMIN role required. Best-selling products by number of orders.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @GetMapping("/api/v1/admin/analytics/top-products")
    public TopProductsResponse topProducts() {
        return analyticsService.topProducts();
    }

    @Operation(summary = "Conversion funnel (admin)", description = "ADMIN role required. Visits, add-to-cart, checkout and paid counts.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @GetMapping("/api/v1/admin/analytics/conversion-funnel")
    public ConversionFunnelResponse conversionFunnel() {
        return analyticsService.conversionFunnel();
    }

    @Operation(summary = "Search keyword report (admin)", description = "ADMIN role required. Most searched keywords with hit counts.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @GetMapping("/api/v1/admin/analytics/search-keywords")
    public SearchKeywordsResponse searchKeywords() {
        return analyticsService.searchKeywords();
    }
}
