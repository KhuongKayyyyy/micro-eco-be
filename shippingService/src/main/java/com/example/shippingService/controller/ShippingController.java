package com.example.shippingService.controller;

import com.example.shippingService.service.ShippingService;
import com.example.shippingService.service.ShippingService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@Tag(name = "Shipping", description = "Shipping fee estimation, providers and shipment tracking")
@RequiredArgsConstructor
public class ShippingController {
    private final ShippingService shippingService;

    @Operation(summary = "Estimate shipping fee", description = "Estimates the fee in VND. Rule table: fee = provider base (GHN 25000, GHTK 20000, VNP 35000) + weight x provider rate per kg (1500 / 1200 / 2000) + location fee (0 for urban districts of Hanoi and HCMC, 5000 for other places in those two cities, 12000 for other provinces). Urban districts also deliver one day faster. Without providerCode the GHN rule is used. All parameters are optional.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "400", description = "Unknown providerCode")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @GetMapping("/api/v1/shipping/fee-estimate")
    public FeeEstimateResponse estimateFee(@Parameter(description = "Parcel weight in kg") @RequestParam(required = false) BigDecimal weight,
                                           @Parameter(description = "Destination province or city, e.g. Hanoi or HCMC (diacritics and spacing are ignored)") @RequestParam(required = false) String province,
                                           @Parameter(description = "Destination district, e.g. Cau Giay or Quan 1") @RequestParam(required = false) String district,
                                           @Parameter(description = "Provider code from /shipping/providers: GHN, GHTK or VNP") @RequestParam(required = false) String providerCode) {
        return shippingService.estimateFee(weight, province, district, providerCode);
    }

    @Operation(summary = "List shipping providers", description = "Returns the available shipping providers.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @GetMapping("/api/v1/shipping/providers")
    public List<ShippingProviderInfo> providers() {
        return shippingService.getProviders();
    }

    @Operation(summary = "Track a shipment", description = "Returns the status and tracking events of a shipment by tracking code.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "Shipment not found")
    @GetMapping("/api/v1/shipping/tracking/{trackingCode}")
    public TrackingResponse tracking(@Parameter(description = "Shipment tracking code") @PathVariable String trackingCode) {
        return shippingService.track(trackingCode);
    }
}
