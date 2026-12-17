package com.example.orderService.client;

import com.example.orderService.client.dto.ProductSnapshot;
import com.example.shared.exception.ExternalServiceException;
import com.example.shared.exception.NotFoundException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/**
 * A 404 from ProductService becomes {@link NotFoundException}; anything else becomes
 * {@link ExternalServiceException}. There is deliberately no fallback price.
 */
@Component
public class ProductClientFallbackFactory implements FallbackFactory<ProductClient> {

    private static final Logger log = LoggerFactory.getLogger(ProductClientFallbackFactory.class);

    @Override
    public ProductClient create(Throwable cause) {
        return sku -> {
            if (cause instanceof FeignException.NotFound) {
                throw new NotFoundException("SKU", sku);
            }
            log.error("ProductService unavailable while resolving SKU {}: {}", sku, cause.toString());
            throw new ExternalServiceException("ProductService is currently unavailable", cause);
        };
    }
}
