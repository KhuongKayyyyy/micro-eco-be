package com.example.orderService.client;

import com.example.orderService.client.dto.CreateShipmentRequest;
import com.example.orderService.client.dto.ShipmentResponse;
import com.example.shared.exception.ExternalServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/** Surfaces any ShippingService failure as {@link ExternalServiceException}; callers decide whether it is fatal. */
@Component
public class ShippingClientFallbackFactory implements FallbackFactory<ShippingClient> {

    private static final Logger log = LoggerFactory.getLogger(ShippingClientFallbackFactory.class);

    @Override
    public ShippingClient create(Throwable cause) {
        return new ShippingClient() {
            @Override
            public ShipmentResponse createShipment(String orderId, CreateShipmentRequest request) {
                throw unavailable("create shipment for order " + orderId, cause);
            }

            @Override
            public ShipmentResponse cancelShipment(String orderId) {
                throw unavailable("cancel shipment for order " + orderId, cause);
            }
        };
    }

    private ExternalServiceException unavailable(String action, Throwable cause) {
        log.warn("ShippingService unavailable ({}): {}", action, cause.toString());
        return new ExternalServiceException("ShippingService is currently unavailable", cause);
    }
}
