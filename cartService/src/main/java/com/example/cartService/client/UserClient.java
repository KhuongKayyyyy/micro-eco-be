package com.example.cartService.client;

import com.example.cartService.client.dto.UserAddress;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.List;

/**
 * Declarative HTTP client for UserService. Reads the saved addresses of a user by forwarding
 * the trusted X-User-Id header (service-to-service, not through the gateway).
 */
@FeignClient(
        name = "userService",
        url = "${clients.user.url:http://localhost:8086}",
        fallbackFactory = UserClientFallbackFactory.class
)
public interface UserClient {

    @GetMapping("/api/v1/users/me/addresses")
    List<UserAddress> getAddresses(@RequestHeader("X-User-Id") String userId);
}
