package com.example.orderService.client;

import com.example.orderService.client.dto.ReservationRequest;
import com.example.orderService.client.dto.ReservationResponse;
import com.example.shared.exception.ExternalServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/**
 * Surfaces any InventoryService failure as {@link ExternalServiceException} (HTTP 502).
 */
@Component
public class InventoryClientFallbackFactory implements FallbackFactory<InventoryClient> {

    private static final Logger log = LoggerFactory.getLogger(InventoryClientFallbackFactory.class);

    @Override
    public InventoryClient create(Throwable cause) {
        return new InventoryClient() {
            @Override
            public ReservationResponse reserve(ReservationRequest request) {
                throw unavailable("reserve", cause);
            }

            @Override
            public void confirm(String reservationId) {
                throw unavailable("confirm " + reservationId, cause);
            }

            @Override
            public void release(String reservationId) {
                throw unavailable("release " + reservationId, cause);
            }
        };
    }

    private ExternalServiceException unavailable(String action, Throwable cause) {
        log.error("InventoryService unavailable ({}): {}", action, cause.toString());
        return new ExternalServiceException("InventoryService is currently unavailable", cause);
    }
}
