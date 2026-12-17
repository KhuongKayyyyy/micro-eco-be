package com.example.cartService.client;

import com.example.cartService.client.dto.ProductSnapshot;
import com.example.shared.exception.ExternalServiceException;
import com.example.shared.exception.NotFoundException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/**
 * Maps a 404 from ProductService to {@link NotFoundException}; every other failure becomes
 * {@link ExternalServiceException}. The cart never falls back to a guessed price.
 */
@Component
public class ProductClientFallbackFactory implements FallbackFactory<ProductClient> {

    private static final Logger log = LoggerFactory.getLogger(ProductClientFallbackFactory.class);

    @Override
    public ProductClient create(Throwable cause) {
        return new ProductClient() {
            @Override
            public ProductSnapshot getSkuSnapshot(String sku) {
                throw translate("SKU", sku, cause);
            }

            @Override
            public ProductSnapshot getProductSnapshot(String productId) {
                throw translate("Product", productId, cause);
            }
        };
    }

    private RuntimeException translate(String resource, String id, Throwable cause) {
        if (cause instanceof FeignException.NotFound) {
            return new NotFoundException(resource, id);
        }
        log.error("ProductService unavailable while resolving {} {}: {}", resource, id, cause.toString());
        return new ExternalServiceException("ProductService is currently unavailable", cause);
    }
}
