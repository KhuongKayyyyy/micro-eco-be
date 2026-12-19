package com.example.userService.controller;

import com.example.userService.service.UserService;
import com.example.userService.service.UserService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.groups.Default;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "User", description = "Authentication (register, login, tokens, password reset), user profile, addresses and admin user management. "
        + "Token semantics: access token 15 minutes; refresh token 7 days and rotated on every refresh; guest token 30 days. Roles: USER, ADMIN, GUEST.")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @Operation(summary = "Register a new account", description = "Creates a USER account and returns an access token (15 minutes) and a refresh token (7 days). Public endpoint.")
    @ApiResponse(responseCode = "201", description = "Account created")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "409", description = "Email already exists")
    @PostMapping("/api/v1/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@RequestBody @Valid RegisterRequest request) {
        return userService.register(request);
    }

    @Operation(summary = "Log in", description = "Authenticates with email and password. Returns an access token (15 minutes) and a refresh token (7 days) plus the user role (USER or ADMIN). Public endpoint.")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Invalid credentials or account is not active")
    @PostMapping("/api/v1/auth/login")
    public AuthResponse login(@RequestBody @Valid LoginRequest request) {
        return userService.login(request);
    }

    @Operation(summary = "Refresh tokens", description = "Exchanges a valid refresh token for a new access token (15 minutes) and a new refresh token (7 days). The refresh token is rotated: the old one is revoked and cannot be reused. Public endpoint.")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Refresh token is invalid, expired or has been revoked")
    @PostMapping("/api/v1/auth/refresh-token")
    public TokenResponse refreshToken(@RequestBody @Valid RefreshTokenRequest request) {
        return userService.refreshToken(request);
    }

    @Operation(summary = "Issue a guest token", description = "Creates an anonymous guest identity (role GUEST) for browsing and guest cart. Returns guestId, accessToken and expiresIn (seconds); the guest token is valid for 30 days and has no refresh token. Public endpoint.")
    @PostMapping("/api/v1/auth/guest-token")
    public GuestTokenResponse guestToken() {
        return userService.guestToken();
    }

    @Operation(summary = "Log out", description = "Revokes the given refresh token. The access token stays valid until it expires (15 minutes). Public endpoint.")
    @ApiResponse(responseCode = "204", description = "Logged out")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @PostMapping("/api/v1/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody @Valid RefreshTokenRequest request) {
        userService.logout(request);
    }

    @Operation(summary = "Request a password reset OTP", description = "Generates a one-time password (OTP) valid for 10 minutes for the given email. Public endpoint.")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "404", description = "User not found")
    @PostMapping("/api/v1/auth/forgot-password")
    public ForgotPasswordResponse forgotPassword(@RequestBody @Valid ForgotPasswordRequest request) {
        return userService.forgotPassword(request);
    }

    @Operation(summary = "Reset password", description = "Sets a new password using the OTP from forgot-password. Public endpoint.")
    @ApiResponse(responseCode = "204", description = "Password reset")
    @ApiResponse(responseCode = "400", description = "Validation failed, OTP is invalid or has expired")
    @ApiResponse(responseCode = "404", description = "User not found")
    @PostMapping("/api/v1/auth/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@RequestBody @Valid ResetPasswordRequest request) {
        userService.resetPassword(request);
    }

    @Operation(summary = "Verify a password reset OTP", description = "Checks that the OTP is correct and not expired. Public endpoint.")
    @ApiResponse(responseCode = "204", description = "OTP verified")
    @ApiResponse(responseCode = "400", description = "Validation failed, OTP is invalid or has expired")
    @ApiResponse(responseCode = "404", description = "User not found")
    @PostMapping("/api/v1/auth/verify-otp")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verifyOtp(@RequestBody @Valid VerifyOtpRequest request) {
        userService.verifyOtp(request);
    }

    @Operation(summary = "Get my profile", description = "Returns the profile and addresses of the signed-in user.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "User not found")
    @GetMapping("/api/v1/users/me")
    public UserMeResponse getMe(@Parameter(description = "Id of the signed-in user, set by the API gateway from the access token") @RequestHeader("X-User-Id") String userId) {
        return userService.getMe(userId);
    }

    @Operation(summary = "Update my profile", description = "Updates profile fields of the signed-in user. When present, email must be a valid email address and phone a valid Vietnamese phone number (0xxxxxxxxx or +84xxxxxxxxx); failures return VALIDATION_ERROR with fieldErrors.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "User not found")
    @ApiResponse(responseCode = "409", description = "Email already exists")
    @PutMapping("/api/v1/users/me")
    public UserMeResponse updateMe(@Parameter(description = "Id of the signed-in user, set by the API gateway from the access token") @RequestHeader("X-User-Id") String userId,
                                   @RequestBody @Valid UpdateMeRequest request) {
        return userService.updateMe(userId, request);
    }

    @Operation(summary = "Update my avatar", description = "Sets the avatar URL of the signed-in user. The URL must be http(s).", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "User not found")
    @PatchMapping("/api/v1/users/me/avatar")
    public UserMeResponse updateAvatar(@Parameter(description = "Id of the signed-in user, set by the API gateway from the access token") @RequestHeader("X-User-Id") String userId,
                                       @RequestBody @Valid UpdateAvatarRequest request) {
        return userService.updateAvatar(userId, request);
    }

    @Operation(summary = "Remove my avatar", description = "Clears the avatar URL of the signed-in user.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "204", description = "Avatar removed")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "User not found")
    @DeleteMapping("/api/v1/users/me/avatar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeAvatar(@Parameter(description = "Id of the signed-in user, set by the API gateway from the access token") @RequestHeader("X-User-Id") String userId) {
        userService.removeAvatar(userId);
    }

    @Operation(summary = "Change my password", description = "Changes the password of the signed-in user. The current password must be correct and the new password must have at least 8 characters with a letter and a digit. On success ALL refresh tokens of the user are revoked, so every other session is signed out once its access token expires (15 minutes); the client should log in again to get a new refresh token.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "204", description = "Password changed")
    @ApiResponse(responseCode = "400", description = "Validation failed or current password is invalid")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "User not found")
    @PatchMapping("/api/v1/users/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Parameter(description = "Id of the signed-in user, set by the API gateway from the access token") @RequestHeader("X-User-Id") String userId,
                               @RequestBody @Valid UpdatePasswordRequest request) {
        userService.changePassword(userId, request);
    }

    @Operation(summary = "List my addresses", description = "Returns the saved addresses of the signed-in user.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "User not found")
    @GetMapping("/api/v1/users/me/addresses")
    public List<AddressResponse> getAddresses(@Parameter(description = "Id of the signed-in user, set by the API gateway from the access token") @RequestHeader("X-User-Id") String userId) {
        return userService.getAddresses(userId);
    }

    @Operation(summary = "Add an address", description = "Adds a new address. recipientName, phone (Vietnamese format), line1 and city are required. type is HOME (default), OFFICE or OTHER. The first address, or one with defaultAddress=true, becomes the single default.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "201", description = "Address created")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "User not found")
    @PostMapping("/api/v1/users/me/addresses")
    @ResponseStatus(HttpStatus.CREATED)
    public AddressResponse addAddress(@Parameter(description = "Id of the signed-in user, set by the API gateway from the access token") @RequestHeader("X-User-Id") String userId,
                                      @RequestBody @Validated({Default.class, OnCreate.class}) AddressRequest request) {
        return userService.addAddress(userId, request);
    }

    @Operation(summary = "Update an address", description = "Partial update of an address owned by the signed-in user; provided fields are validated. defaultAddress=true makes it the only default. defaultAddress=false on the current default is rejected with 400: set another address as default instead.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "User or address not found")
    @PutMapping("/api/v1/users/me/addresses/{addressId}")
    public AddressResponse updateAddress(@Parameter(description = "Id of the signed-in user, set by the API gateway from the access token") @RequestHeader("X-User-Id") String userId,
                                         @Parameter(description = "Address id") @PathVariable String addressId,
                                         @RequestBody @Valid AddressRequest request) {
        return userService.updateAddress(userId, addressId, request);
    }

    @Operation(summary = "Delete an address", description = "Deletes an address owned by the signed-in user.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "204", description = "Address deleted")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "User or address not found")
    @DeleteMapping("/api/v1/users/me/addresses/{addressId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAddress(@Parameter(description = "Id of the signed-in user, set by the API gateway from the access token") @RequestHeader("X-User-Id") String userId,
                              @Parameter(description = "Address id") @PathVariable String addressId) {
        userService.deleteAddress(userId, addressId);
    }

    @Operation(summary = "Admin: list users", description = "Returns all users. Requires the ADMIN role.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @GetMapping("/api/v1/admin/users")
    public List<AdminUserResponse> listUsers() {
        return userService.listUsers();
    }

    @Operation(summary = "Admin: get a user", description = "Returns one user by id. Requires the ADMIN role.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @ApiResponse(responseCode = "404", description = "User not found")
    @GetMapping("/api/v1/admin/users/{userId}")
    public AdminUserResponse getUser(@Parameter(description = "User id") @PathVariable String userId) {
        return userService.getUser(userId);
    }

    @Operation(summary = "Admin: update user status", description = "Changes the status of a user (for example to lock an account). Requires the ADMIN role.", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @ApiResponse(responseCode = "404", description = "User not found")
    @PatchMapping("/api/v1/admin/users/{userId}/status")
    public AdminUserResponse updateUserStatus(@Parameter(description = "User id") @PathVariable String userId,
                                              @RequestBody @Valid AdminUserStatusUpdateRequest request) {
        return userService.updateUserStatus(userId, request);
    }
}
