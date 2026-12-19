package com.example.shippingService.service;

import com.example.shared.exception.NotFoundException;
import com.example.shared.exception.ValidationException;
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
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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

    /** Fee rule table per provider: base fee, fee per weight unit (kg) and delivery days. */
    private record FeeRule(long baseFee, long perWeightUnit, int days) { }

    private static final FeeRule DEFAULT_RULE = new FeeRule(25000, 1500, 2);
    private static final Map<String, FeeRule> FEE_RULES = Map.of(
            "GHN", DEFAULT_RULE,
            "GHTK", new FeeRule(20000, 1200, 4),
            "VNP", new FeeRule(35000, 2000, 1)
    );

    private static final long METRO_LOCATION_FEE = 5000;
    private static final long OTHER_PROVINCE_LOCATION_FEE = 12000;
    private static final long INNER_DISTRICT_LOCATION_FEE = 0;

    private static final Set<String> HANOI_ALIASES = Set.of("hanoi", "hn", "thanhphohanoi", "tphanoi");
    private static final Set<String> HCMC_ALIASES = Set.of("hcmc", "hcm", "tphcm", "hochiminh", "hochiminhcity",
            "thanhphohochiminh", "tphochiminh", "saigon");
    private static final Set<String> HANOI_URBAN_DISTRICTS = Set.of("badinh", "hoankiem", "haibatrung", "dongda",
            "tayho", "caugiay", "thanhxuan", "hoangmai", "longbien", "namtuliem", "bactuliem", "hadong");
    private static final Set<String> HCMC_URBAN_DISTRICTS = Set.of("1", "3", "4", "5", "6", "7", "8", "10", "11", "12",
            "binhthanh", "phunhuan", "tanbinh", "tanphu", "govap", "binhtan", "thuduc");

    /** Old signature kept for existing callers; no provider means the default (GHN) rule. */
    public FeeEstimateResponse estimateFee(BigDecimal weight, String province, String district) {
        return estimateFee(weight, province, district, null);
    }

    /**
     * Fee = provider base + weight x provider per-kg rate + location fee.
     * Location fee: 0 for urban districts of Hanoi/HCMC, 5000 for other places in those cities (or when the
     * district is unknown), 12000 for every other province. Urban districts also deliver one day faster.
     */
    public FeeEstimateResponse estimateFee(BigDecimal weight, String province, String district, String providerCode) {
        String code = providerCode == null || providerCode.isBlank() ? null : providerCode.trim().toUpperCase();
        FeeRule rule = code == null ? DEFAULT_RULE : FEE_RULES.get(code);
        if (rule == null) {
            throw new ValidationException("Unknown shipping provider: " + providerCode);
        }
        BigDecimal base = BigDecimal.valueOf(rule.baseFee());
        BigDecimal weightFee = weight != null && weight.signum() > 0
                ? weight.multiply(BigDecimal.valueOf(rule.perWeightUnit())) : BigDecimal.ZERO;

        String city = normalize(province);
        boolean hanoi = HANOI_ALIASES.contains(city);
        boolean hcmc = HCMC_ALIASES.contains(city);
        boolean urbanDistrict = (hanoi && HANOI_URBAN_DISTRICTS.contains(normalizeDistrict(district)))
                || (hcmc && HCMC_URBAN_DISTRICTS.contains(normalizeDistrict(district)));
        long locationFee = urbanDistrict ? INNER_DISTRICT_LOCATION_FEE
                : (hanoi || hcmc) ? METRO_LOCATION_FEE : OTHER_PROVINCE_LOCATION_FEE;
        int days = urbanDistrict ? Math.max(1, rule.days() - 1) : rule.days();

        return FeeEstimateResponse.builder()
                .shippingFee(base.add(weightFee).add(BigDecimal.valueOf(locationFee)))
                .currency("VND")
                .estimatedDays(days)
                .providerCode(code == null ? "GHN" : code)
                .baseFee(base)
                .weightFee(weightFee)
                .locationFee(BigDecimal.valueOf(locationFee))
                .build();
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String stripped = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
        return stripped.replaceAll("[^a-z0-9]", "");
    }

    private static String normalizeDistrict(String district) {
        return normalize(district)
                .replaceFirst("^(quan|district|q)(?=\\d)", "")
                .replaceFirst("^quan", "");
    }

    public List<ShippingProviderInfo> getProviders() {
        return PROVIDERS;
    }

    public TrackingResponse track(String trackingCode) {
        ShipmentRecord shipment = findByTrackingCode(trackingCode);
        return TrackingResponse.from(shipment);
    }

    public ShipmentStatusResponse createShipment(String orderId, @Valid CreateShipmentRequest request) {
        ShipmentRecord existing = shipmentRepository.findByOrderId(orderId).orElse(null);
        if (existing != null && existing.getStatus() != ShipmentStatus.CANCELED) {
            // One shipment per order: repeating the call returns it unchanged (keeps the tracking code)
            return ShipmentStatusResponse.from(existing);
        }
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
        private String providerCode;
        private BigDecimal baseFee;
        private BigDecimal weightFee;
        private BigDecimal locationFee;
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
