package com.example.shippingService.service;

import com.example.shared.exception.ValidationException;
import com.example.shippingService.entity.ShipmentRecord;
import com.example.shippingService.entity.ShipmentStatus;
import com.example.shippingService.repository.ShipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShippingServiceFeeTest {

    private ShipmentRepository repository;
    private ShippingService service;

    @BeforeEach
    void setUp() {
        repository = mock(ShipmentRepository.class);
        service = new ShippingService(repository);
    }

    @Test
    void oldParametersKeepTheLegacyFormula() {
        ShippingService.FeeEstimateResponse hanoi = service.estimateFee(new BigDecimal("2"), "Hanoi", null);
        assertEquals(0, new BigDecimal("33000").compareTo(hanoi.getShippingFee()));
        ShippingService.FeeEstimateResponse other = service.estimateFee(new BigDecimal("2"), "Da Nang", null);
        assertEquals(0, new BigDecimal("40000").compareTo(other.getShippingFee()));
        assertEquals(2, other.getEstimatedDays());
    }

    @Test
    void providerChangesBaseWeightRateAndDays() {
        ShippingService.FeeEstimateResponse ghtk = service.estimateFee(new BigDecimal("1"), "Da Nang", null, "ghtk");
        assertEquals(0, new BigDecimal("33200").compareTo(ghtk.getShippingFee()));
        assertEquals(4, ghtk.getEstimatedDays());
        ShippingService.FeeEstimateResponse vnp = service.estimateFee(new BigDecimal("1"), "Da Nang", null, "VNP");
        assertEquals(0, new BigDecimal("49000").compareTo(vnp.getShippingFee()));
    }

    @Test
    void urbanDistrictOfBigCityGetsDiscountAndFasterDelivery() {
        ShippingService.FeeEstimateResponse inner = service.estimateFee(null, "Hà Nội", "Cầu Giấy", "GHN");
        assertEquals(0, new BigDecimal("25000").compareTo(inner.getShippingFee()));
        assertEquals(1, inner.getEstimatedDays());
        ShippingService.FeeEstimateResponse hcmcInner = service.estimateFee(null, "Ho Chi Minh", "Quận 1", "GHN");
        assertEquals(0, new BigDecimal("25000").compareTo(hcmcInner.getShippingFee()));
        ShippingService.FeeEstimateResponse outer = service.estimateFee(null, "Hanoi", "Ba Vi", "GHN");
        assertEquals(0, new BigDecimal("30000").compareTo(outer.getShippingFee()));
    }

    @Test
    void unknownProviderIsRejected() {
        assertThrows(ValidationException.class, () -> service.estimateFee(null, "Hanoi", null, "NOPE"));
    }

    @Test
    void createShipmentIsIdempotentPerOrder() {
        ShipmentRecord existing = ShipmentRecord.builder()
                .id("o1").orderId("o1").trackingCode("TRK-1").status(ShipmentStatus.CREATED).build();
        when(repository.findByOrderId("o1")).thenReturn(Optional.of(existing));
        ShippingService.CreateShipmentRequest request = new ShippingService.CreateShipmentRequest();
        request.setProvider("GHN");
        request.setServiceLevel("STANDARD");

        ShippingService.ShipmentStatusResponse response = service.createShipment("o1", request);

        assertEquals("TRK-1", response.getTrackingCode());
        verify(repository, never()).save(any());
    }
}
