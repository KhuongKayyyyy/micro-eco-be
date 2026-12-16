package com.example.analyticsService.controller;

import com.example.analyticsService.service.AnalyticsService;
import com.example.analyticsService.service.AnalyticsService.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class AnalyticsController {
    private final AnalyticsService analyticsService;

    @PostMapping("/internal/v1/analytics/events")
    public void ingestEvent(@RequestBody @Valid AnalyticsEventRequest request) {
        analyticsService.ingestEvent(request);
    }

    @PostMapping("/internal/v1/analytics/orders/snapshot")
    public void ingestOrderSnapshot(@RequestBody @Valid OrderSnapshotRequest request) {
        analyticsService.ingestOrderSnapshot(request);
    }

    @PostMapping("/internal/v1/analytics/products/snapshot")
    public void ingestProductSnapshot(@RequestBody @Valid ProductSnapshotRequest request) {
        analyticsService.ingestProductSnapshot(request);
    }

    @GetMapping("/api/v1/admin/analytics/kpi-overview")
    public KpiOverviewResponse kpiOverview() {
        return analyticsService.kpiOverview();
    }

    @GetMapping("/api/v1/admin/analytics/revenue")
    public RevenueResponse revenue() {
        return analyticsService.revenue();
    }

    @GetMapping("/api/v1/admin/analytics/top-products")
    public TopProductsResponse topProducts() {
        return analyticsService.topProducts();
    }

    @GetMapping("/api/v1/admin/analytics/conversion-funnel")
    public ConversionFunnelResponse conversionFunnel() {
        return analyticsService.conversionFunnel();
    }

    @GetMapping("/api/v1/admin/analytics/search-keywords")
    public SearchKeywordsResponse searchKeywords() {
        return analyticsService.searchKeywords();
    }
}
