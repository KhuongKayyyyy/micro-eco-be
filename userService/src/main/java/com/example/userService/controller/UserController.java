package com.example.userService.controller;

import com.example.userService.service.UserService;
import com.example.userService.service.UserService.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @PostMapping("/api/v1/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@RequestBody @Valid RegisterRequest request) {
        return userService.register(request);
    }

    @PostMapping("/api/v1/auth/login")
    public AuthResponse login(@RequestBody @Valid LoginRequest request) {
        return userService.login(request);
    }

    @PostMapping("/api/v1/auth/refresh-token")
    public TokenResponse refreshToken(@RequestBody @Valid RefreshTokenRequest request) {
        return userService.refreshToken(request);
    }

    @PostMapping("/api/v1/auth/guest-token")
    public GuestTokenResponse guestToken() {
        return userService.guestToken();
    }

    @PostMapping("/api/v1/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody @Valid RefreshTokenRequest request) {
        userService.logout(request);
    }

    @PostMapping("/api/v1/auth/forgot-password")
    public ForgotPasswordResponse forgotPassword(@RequestBody @Valid ForgotPasswordRequest request) {
        return userService.forgotPassword(request);
    }

    @PostMapping("/api/v1/auth/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@RequestBody @Valid ResetPasswordRequest request) {
        userService.resetPassword(request);
    }

    @PostMapping("/api/v1/auth/verify-otp")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verifyOtp(@RequestBody @Valid VerifyOtpRequest request) {
        userService.verifyOtp(request);
    }

    @GetMapping("/api/v1/users/me")
    public UserMeResponse getMe(@RequestHeader("X-User-Id") String userId) {
        return userService.getMe(userId);
    }

    @PutMapping("/api/v1/users/me")
    public UserMeResponse updateMe(@RequestHeader("X-User-Id") String userId,
                                   @RequestBody @Valid UpdateMeRequest request) {
        return userService.updateMe(userId, request);
    }

    @PatchMapping("/api/v1/users/me/avatar")
    public UserMeResponse updateAvatar(@RequestHeader("X-User-Id") String userId,
                                       @RequestBody @Valid UpdateAvatarRequest request) {
        return userService.updateAvatar(userId, request);
    }

    @PatchMapping("/api/v1/users/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@RequestHeader("X-User-Id") String userId,
                               @RequestBody @Valid UpdatePasswordRequest request) {
        userService.changePassword(userId, request);
    }

    @GetMapping("/api/v1/users/me/addresses")
    public List<AddressResponse> getAddresses(@RequestHeader("X-User-Id") String userId) {
        return userService.getAddresses(userId);
    }

    @PostMapping("/api/v1/users/me/addresses")
    @ResponseStatus(HttpStatus.CREATED)
    public AddressResponse addAddress(@RequestHeader("X-User-Id") String userId,
                                      @RequestBody @Valid AddressRequest request) {
        return userService.addAddress(userId, request);
    }

    @PutMapping("/api/v1/users/me/addresses/{addressId}")
    public AddressResponse updateAddress(@RequestHeader("X-User-Id") String userId,
                                         @PathVariable String addressId,
                                         @RequestBody @Valid AddressRequest request) {
        return userService.updateAddress(userId, addressId, request);
    }

    @DeleteMapping("/api/v1/users/me/addresses/{addressId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAddress(@RequestHeader("X-User-Id") String userId,
                              @PathVariable String addressId) {
        userService.deleteAddress(userId, addressId);
    }

    @GetMapping("/api/v1/admin/users")
    public List<AdminUserResponse> listUsers() {
        return userService.listUsers();
    }

    @GetMapping("/api/v1/admin/users/{userId}")
    public AdminUserResponse getUser(@PathVariable String userId) {
        return userService.getUser(userId);
    }

    @PatchMapping("/api/v1/admin/users/{userId}/status")
    public AdminUserResponse updateUserStatus(@PathVariable String userId,
                                              @RequestBody @Valid AdminUserStatusUpdateRequest request) {
        return userService.updateUserStatus(userId, request);
    }

    @GetMapping("/internal/v1/users/{userId}/summary")
    public UserSummaryResponse getSummary(@PathVariable String userId) {
        return userService.getSummary(userId);
    }

    @PostMapping("/internal/v1/users/batch-summary")
    public List<UserSummaryResponse> batchSummary(@RequestBody @Valid BatchSummaryRequest request) {
        return userService.getBatchSummary(request);
    }
}
