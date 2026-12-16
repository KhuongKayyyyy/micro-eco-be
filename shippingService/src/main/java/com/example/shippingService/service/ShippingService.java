package com.example.shippingService.service;

import com.example.shared.exception.NotFoundException;
import com.example.shippingService.entity.ShipmentEvent;
import com.example.shippingService.entity.ShipmentRecord;
import com.example.shippingService.entity.ShipmentStatus;
import com.example.shippingService.repository.ShipmentRepository;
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
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ShippingService {

    private static final Logger log = LoggerFactory.getLogger(ShippingService.class);

    private final ShipmentRepository shipmentRepository;

    private static final List<ShippingProviderInfo> PROVIDERS = List.of(
            new ShippingProviderInfo("GHN", "STANDARD", "Giao hang nhanh"),
            new ShippingProviderInfo("GHTK", "ECONOMY", "Giao hang tiet kiem"),
            new ShippingProviderInfo("VNP", "EXPRESS", "Viettel Post")
    );

    public FeeEstimateResponse estimateFee(BigDecimal weight, String province, String district) {
        BigDecimal base = BigDecimal.valueOf(25000);
        BigDecimal weightFee = weight != null ? weight.multiply(BigDecimal.valueOf(1500)) : BigDecimal.ZERO;
        BigDecimal locationFee = "Hanoi".equalsIgnoreCase(province) || "HCMC".equalsIgnoreCase(province)
                ? BigDecimal.valueOf(5000) : BigDecimal.valueOf(12000);
        return FeeEstimateResponse.builder()
                .shippingFee(base.add(weightFee).add(locationFee))
                .currency("VND")
                .estimatedDays(2)
                .build();
    }

    public List<ShippingProviderInfo> getProviders() {
        return PROVIDERS;
    }

    public TrackingResponse track(String trackingCode) {
        ShipmentRecord shipment = findByTrackingCode(trackingCode);
        return TrackingResponse.from(shipment);
    }

    public ShipmentStatusResponse createShipment(String orderId, @Valid CreateShipmentRequest request) {
        String trackingCode = request.getTrackingCode() != null ? request.getTrackingCode() : "TRK-" + UUID.randomUUID();
        ShipmentRecord shipment = ShipmentRecord.builder()
                .id(orderId)
                .orderId(orderId)
                .trackingCode(trackingCode)
                .provider(request.getProvider())
                .serviceLevel(request.getServiceLevel())
                .shippingFee(request.getShippingFee() != null ? request.getShippingFee() : BigDecimal.valueOf(30000))
                .codAmount(request.getCodAmount() != null ? request.getCodAmount() : BigDecimal.ZERO)
                .status(ShipmentStatus.CREATED)
                .eta(LocalDate.now().plusDays(3))
                .events(new java.util.ArrayList<>(List.of(ShipmentEvent.builder()
                        .status("CREATED")
                        .message("Shipment created")
                        .at(LocalDateTime.now())
                        .build())))
                .build();
        log.info("Creating shipment for order {} with tracking code {}", orderId, trackingCode);
        return ShipmentStatusResponse.from(shipmentRepository.save(shipment));
    }

    public ShipmentStatusResponse cancelShipment(String orderId) {
        ShipmentRecord shipment = findByOrderId(orderId);
        shipment.setStatus(ShipmentStatus.CANCELED);
        appendEvent(shipment, "CANCELED", "Shipment canceled");
        log.info("Canceling shipment for order {}", orderId);
        return ShipmentStatusResponse.from(shipmentRepository.save(shipment));
    }

    public ShipmentStatusResponse getOrderStatus(String orderId) {
        return ShipmentStatusResponse.from(findByOrderId(orderId));
    }

    public ShipmentStatusResponse handleWebhook(String provider, @Valid ShipmentWebhookRequest request) {
        ShipmentRecord shipment = findByTrackingCode(request.getTrackingCode());
        shipment.setStatus(ShipmentStatus.valueOf(request.getStatus().toUpperCase()));
        appendEvent(shipment, request.getStatus().toUpperCase(), "Webhook from " + provider);
        log.info("Applying {} webhook to shipment {}", provider, shipment.getTrackingCode());
        return ShipmentStatusResponse.from(shipmentRepository.save(shipment));
    }

    private ShipmentRecord findByOrderId(String orderId) {
        return shipmentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new NotFoundException("Shipment not found"));
    }

    private ShipmentRecord findByTrackingCode(String trackingCode) {
        return shipmentRepository.findByTrackingCode(trackingCode)
                .orElseThrow(() -> new NotFoundException("Shipment not found"));
    }

    private void appendEvent(ShipmentRecord shipment, String status, String message) {
        shipment.getEvents().add(ShipmentEvent.builder()
                .status(status)
                .message(message)
                .at(LocalDateTime.now())
                .build());
    }

    @Data
    @Builder
    public static class FeeEstimateResponse {
        private BigDecimal shippingFee;
        private String currency;
        private Integer estimatedDays;
    }

    @Data
    @Builder
    public static class ShippingProviderInfo {
        private String code;
        private String serviceLevel;
        private String name;
    }

    @Data
    @Builder
    public static class TrackingResponse {
        private String orderId;
        private String trackingCode;
        private String provider;
        private String status;
        private LocalDate eta;
        private List<ShipmentEventResponse> events;

        private static TrackingResponse from(ShipmentRecord shipment) {
            return TrackingResponse.builder()
                    .orderId(shipment.getOrderId())
                    .trackingCode(shipment.getTrackingCode())
                    .provider(shipment.getProvider())
                    .status(shipment.getStatus().name())
                    .eta(shipment.getEta())
                    .events(shipment.getEvents().stream().map(ShipmentEventResponse::from).toList())
                    .build();
        }
    }

    @Data
    @Builder
    public static class ShipmentEventResponse {
        private String status;
        private String message;
        private LocalDateTime at;

        private static ShipmentEventResponse from(ShipmentEvent event) {
            return ShipmentEventResponse.builder()
                    .status(event.getStatus())
                    .message(event.getMessage())
                    .at(event.getAt())
                    .build();
        }
    }

    @Data
    @Builder
    public static class ShipmentStatusResponse {
        private String orderId;
        private String trackingCode;
        private String provider;
        private String serviceLevel;
        private String status;
        private LocalDate eta;
        private BigDecimal shippingFee;
        private BigDecimal codAmount;

        private static ShipmentStatusResponse from(ShipmentRecord shipment) {
            return ShipmentStatusResponse.builder()
                    .orderId(shipment.getOrderId())
                    .trackingCode(shipment.getTrackingCode())
                    .provider(shipment.getProvider())
                    .serviceLevel(shipment.getServiceLevel())
                    .status(shipment.getStatus().name())
                    .eta(shipment.getEta())
                    .shippingFee(shipment.getShippingFee())
                    .codAmount(shipment.getCodAmount())
                    .build();
        }
    }

    @Data
    public static class CreateShipmentRequest {
        @NotBlank
        private String provider;
        @NotBlank
        private String serviceLevel;
        private String trackingCode;
        private BigDecimal shippingFee;
        private BigDecimal codAmount;
    }

    @Data
    public static class ShipmentWebhookRequest {
        @NotBlank
        private String trackingCode;
        @NotBlank
        private String status;
        private String note;
    }
}
