package com.example.userService.controller;

import com.example.userService.service.UserService;
import com.example.userService.service.UserService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Internal - User", description = "Service-to-service endpoints of userService. Blocked by the API gateway.")
@RequiredArgsConstructor
public class InternalUserController {
    private final UserService userService;

    @Operation(summary = "Get user summary", description = "Service-to-service only; blocked by the API gateway. Returns a short summary of one user.")
    @ApiResponse(responseCode = "404", description = "User not found")
    @GetMapping("/internal/v1/users/{userId}/summary")
    public UserSummaryResponse getSummary(@Parameter(description = "User id") @PathVariable String userId) {
        return userService.getSummary(userId);
    }

    @Operation(summary = "Batch user summaries", description = "Service-to-service only; blocked by the API gateway. Returns summaries for several user ids.")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @PostMapping("/internal/v1/users/batch-summary")
    public List<UserSummaryResponse> batchSummary(@RequestBody @Valid BatchSummaryRequest request) {
        return userService.getBatchSummary(request);
    }
}
