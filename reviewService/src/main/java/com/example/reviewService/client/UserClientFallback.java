package com.example.reviewService.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Fallback used when UserService is unavailable: no summary, the caller applies a default name.
 */
@Component
public class UserClientFallback implements UserClient {

    private static final Logger log = LoggerFactory.getLogger(UserClientFallback.class);

    @Override
    public UserSummary getSummary(String userId) {
        log.warn("UserService unavailable - author name of user {} falls back to the default", userId);
        return null;
    }
}
