package com.example.cartService.client;

import com.example.cartService.client.dto.UserAddress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;

/** Returns no addresses when UserService is down; the preview then shows only the selected address id. */
@Component
public class UserClientFallbackFactory implements FallbackFactory<UserClient> {

    private static final Logger log = LoggerFactory.getLogger(UserClientFallbackFactory.class);

    @Override
    public UserClient create(Throwable cause) {
        return userId -> {
            log.warn("UserService unavailable while loading addresses of user {}: {}", userId, cause.toString());
            return List.of();
        };
    }
}
