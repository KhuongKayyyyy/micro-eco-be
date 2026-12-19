package com.example.reviewService.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Declarative HTTP client for UserService, used to store the author display name.
 */
@FeignClient(
        name = "userService",
        url = "${clients.user.url:http://localhost:8086}",
        fallback = UserClientFallback.class
)
public interface UserClient {

    @GetMapping("/internal/v1/users/{userId}/summary")
    UserSummary getSummary(@PathVariable("userId") String userId);

    class UserSummary {
        private String fullName;

        public String getFullName() {
            return fullName;
        }

        public void setFullName(String fullName) {
            this.fullName = fullName;
        }
    }
}
