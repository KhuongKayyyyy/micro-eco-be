package com.example.userService.service;

import com.example.shared.exception.ConflictException;
import com.example.shared.exception.NotFoundException;
import com.example.shared.exception.UnauthorizedException;
import com.example.shared.exception.ValidationException;
import com.example.userService.entity.Address;
import com.example.userService.entity.User;
import com.example.userService.entity.UserStatus;
import com.example.userService.repository.UserRepository;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;

    public AuthResponse register(@Valid RegisterRequest request) {
        ensureEmailAvailable(request.getEmail(), null);
        User user = User.builder()
                .id(UUID.randomUUID().toString())
                .email(request.getEmail())
                .password(request.getPassword())
                .fullName(request.getFullName())
                .phone(request.getPhone())
                .status(UserStatus.ACTIVE)
                .addresses(new ArrayList<>())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        log.info("Registering new user with email {}", user.getEmail());
        return issueTokens(user);
    }

    public AuthResponse login(@Valid LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.getEmail())
                .orElseThrow(() -> new UnauthorizedException("Invalid credentials"));
        if (!user.getPassword().equals(request.getPassword())) {
            throw new UnauthorizedException("Invalid credentials");
        }
        return issueTokens(user);
    }

    public TokenResponse refreshToken(@Valid RefreshTokenRequest request) {
        User user = getUserByRefreshToken(request.getRefreshToken());
        TokenResponse response = TokenResponse.builder()
                .accessToken(UUID.randomUUID().toString())
                .refreshToken(user.getRefreshToken())
                .build();
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
        return response;
    }

    public void logout(@Valid RefreshTokenRequest request) {
        User user = getUserByRefreshToken(request.getRefreshToken());
        user.setRefreshToken(null);
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
    }

    public ForgotPasswordResponse forgotPassword(@Valid ForgotPasswordRequest request) {
        User user = findByEmail(request.getEmail());
        String otp = generateOtp();
        user.setOtp(otp);
        user.setOtpExpiresAt(LocalDateTime.now().plusMinutes(10));
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
        return ForgotPasswordResponse.builder()
                .email(user.getEmail())
                .otp(otp)
                .message("OTP has been generated")
                .build();
    }

    public void verifyOtp(@Valid VerifyOtpRequest request) {
        User user = findByEmail(request.getEmail());
        validateOtp(user, request.getOtp());
        user.setOtpVerified(true);
        userRepository.save(user);
    }

    public void resetPassword(@Valid ResetPasswordRequest request) {
        User user = findByEmail(request.getEmail());
        validateOtp(user, request.getOtp());
        user.setPassword(request.getNewPassword());
        user.setOtp(null);
        user.setOtpVerified(false);
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
    }

    public UserMeResponse getMe(String userId) {
        return toMeResponse(findUser(userId));
    }

    public UserMeResponse updateMe(String userId, @Valid UpdateMeRequest request) {
        User user = findUser(userId);
        ensureEmailAvailable(request.getEmail(), user.getId());
        if (request.getEmail() != null) {
            user.setEmail(request.getEmail());
        }
        if (request.getFullName() != null) {
            user.setFullName(request.getFullName());
        }
        if (request.getPhone() != null) {
            user.setPhone(request.getPhone());
        }
        user.setUpdatedAt(LocalDateTime.now());
        return toMeResponse(userRepository.save(user));
    }

    public UserMeResponse updateAvatar(String userId, @Valid UpdateAvatarRequest request) {
        User user = findUser(userId);
        user.setAvatarUrl(request.getAvatarUrl());
        user.setUpdatedAt(LocalDateTime.now());
        return toMeResponse(userRepository.save(user));
    }

    public void changePassword(String userId, @Valid UpdatePasswordRequest request) {
        User user = findUser(userId);
        if (!user.getPassword().equals(request.getCurrentPassword())) {
            throw new ValidationException("Current password is invalid");
        }
        user.setPassword(request.getNewPassword());
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
    }

    public List<AddressResponse> getAddresses(String userId) {
        return findUser(userId).getAddresses().stream().map(AddressResponse::from).toList();
    }

    public AddressResponse addAddress(String userId, @Valid AddressRequest request) {
        User user = findUser(userId);
        Address address = Address.builder()
                .id(UUID.randomUUID().toString())
                .recipientName(request.getRecipientName())
                .phone(request.getPhone())
                .line1(request.getLine1())
                .ward(request.getWard())
                .district(request.getDistrict())
                .city(request.getCity())
                .defaultAddress(Boolean.TRUE.equals(request.getDefaultAddress()) || user.getAddresses().isEmpty())
                .build();
        if (address.isDefaultAddress()) {
            user.getAddresses().forEach(item -> item.setDefaultAddress(false));
        }
        user.getAddresses().add(address);
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
        return AddressResponse.from(address);
    }

    public AddressResponse updateAddress(String userId, String addressId, @Valid AddressRequest request) {
        User user = findUser(userId);
        Address address = findAddress(user, addressId);
        if (request.getRecipientName() != null) {
            address.setRecipientName(request.getRecipientName());
        }
        if (request.getPhone() != null) {
            address.setPhone(request.getPhone());
        }
        if (request.getLine1() != null) {
            address.setLine1(request.getLine1());
        }
        if (request.getWard() != null) {
            address.setWard(request.getWard());
        }
        if (request.getDistrict() != null) {
            address.setDistrict(request.getDistrict());
        }
        if (request.getCity() != null) {
            address.setCity(request.getCity());
        }
        if (request.getDefaultAddress() != null && request.getDefaultAddress()) {
            user.getAddresses().forEach(item -> item.setDefaultAddress(false));
            address.setDefaultAddress(true);
        }
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
        return AddressResponse.from(address);
    }

    public void deleteAddress(String userId, String addressId) {
        User user = findUser(userId);
        Address address = findAddress(user, addressId);
        user.getAddresses().remove(address);
        if (!user.getAddresses().isEmpty() && user.getAddresses().stream().noneMatch(Address::isDefaultAddress)) {
            user.getAddresses().get(0).setDefaultAddress(true);
        }
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
    }

    public List<AdminUserResponse> listUsers() {
        return userRepository.findAll().stream().map(AdminUserResponse::from).toList();
    }

    public AdminUserResponse getUser(String userId) {
        return AdminUserResponse.from(findUser(userId));
    }

    public AdminUserResponse updateUserStatus(String userId, @Valid AdminUserStatusUpdateRequest request) {
        User user = findUser(userId);
        user.setStatus(UserStatus.valueOf(request.getStatus().toUpperCase()));
        user.setUpdatedAt(LocalDateTime.now());
        return AdminUserResponse.from(userRepository.save(user));
    }

    public UserSummaryResponse getSummary(String userId) {
        return UserSummaryResponse.from(findUser(userId));
    }

    public List<UserSummaryResponse> getBatchSummary(@Valid BatchSummaryRequest request) {
        return request.getUserIds().stream()
                .map(this::findUser)
                .map(UserSummaryResponse::from)
                .toList();
    }

    private AuthResponse issueTokens(User user) {
        String accessToken = UUID.randomUUID().toString();
        String refreshToken = UUID.randomUUID().toString();
        user.setRefreshToken(refreshToken);
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
        return AuthResponse.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .build();
    }

    private User getUserByRefreshToken(String refreshToken) {
        return userRepository.findByRefreshToken(refreshToken)
                .orElseThrow(() -> new UnauthorizedException("Refresh token is invalid"));
    }

    private User findByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    private User findUser(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User", userId));
    }

    private Address findAddress(User user, String addressId) {
        return user.getAddresses().stream()
                .filter(address -> address.getId().equals(addressId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Address", addressId));
    }

    private void ensureEmailAvailable(String email, String userIdToIgnore) {
        if (email == null) {
            return;
        }
        userRepository.findByEmailIgnoreCase(email)
                .filter(existing -> !existing.getId().equals(userIdToIgnore))
                .ifPresent(existing -> {
                    throw new ConflictException("Email already exists");
                });
    }

    private void validateOtp(User user, String otp) {
        if (user.getOtp() == null || !user.getOtp().equals(otp)) {
            throw new ValidationException("OTP is invalid");
        }
        if (user.getOtpExpiresAt() != null && user.getOtpExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ValidationException("OTP has expired");
        }
    }

    private String generateOtp() {
        return String.valueOf(100000 + (int) (Math.random() * 900000));
    }

    private UserMeResponse toMeResponse(User user) {
        return UserMeResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .avatarUrl(user.getAvatarUrl())
                .status(user.getStatus().name())
                .addresses(user.getAddresses().stream().map(AddressResponse::from).toList())
                .build();
    }

    @Data
    public static class RegisterRequest {
        @NotBlank
        private String email;
        @NotBlank
        private String password;
        @NotBlank
        private String fullName;
        private String phone;
    }

    @Data
    public static class LoginRequest {
        @NotBlank
        private String email;
        @NotBlank
        private String password;
    }

    @Data
    public static class RefreshTokenRequest {
        @NotBlank
        private String refreshToken;
    }

    @Data
    @Builder
    public static class TokenResponse {
        private String accessToken;
        private String refreshToken;
    }

    @Data
    @Builder
    public static class AuthResponse {
        private String userId;
        private String email;
        private String fullName;
        private String accessToken;
        private String refreshToken;
    }

    @Data
    @Builder
    public static class ForgotPasswordResponse {
        private String email;
        private String otp;
        private String message;
    }

    @Data
    public static class ForgotPasswordRequest {
        @NotBlank
        private String email;
    }

    @Data
    public static class VerifyOtpRequest {
        @NotBlank
        private String email;
        @NotBlank
        private String otp;
    }

    @Data
    public static class ResetPasswordRequest {
        @NotBlank
        private String email;
        @NotBlank
        private String otp;
        @NotBlank
        private String newPassword;
    }

    @Data
    @Builder
    public static class UserMeResponse {
        private String id;
        private String email;
        private String fullName;
        private String phone;
        private String avatarUrl;
        private String status;
        private List<AddressResponse> addresses;
    }

    @Data
    public static class UpdateMeRequest {
        private String email;
        private String fullName;
        private String phone;
    }

    @Data
    public static class UpdateAvatarRequest {
        @NotBlank
        private String avatarUrl;
    }

    @Data
    public static class UpdatePasswordRequest {
        @NotBlank
        private String currentPassword;
        @NotBlank
        private String newPassword;
    }

    @Data
    public static class AddressRequest {
        private String recipientName;
        private String phone;
        private String line1;
        private String ward;
        private String district;
        private String city;
        private Boolean defaultAddress;
    }

    @Data
    @Builder
    public static class AddressResponse {
        private String id;
        private String recipientName;
        private String phone;
        private String line1;
        private String ward;
        private String district;
        private String city;
        private Boolean defaultAddress;

        private static AddressResponse from(Address address) {
            return AddressResponse.builder()
                    .id(address.getId())
                    .recipientName(address.getRecipientName())
                    .phone(address.getPhone())
                    .line1(address.getLine1())
                    .ward(address.getWard())
                    .district(address.getDistrict())
                    .city(address.getCity())
                    .defaultAddress(address.isDefaultAddress())
                    .build();
        }
    }

    @Data
    @Builder
    public static class AdminUserResponse {
        private String id;
        private String email;
        private String fullName;
        private String phone;
        private String status;
        private String avatarUrl;
        private int addressCount;

        private static AdminUserResponse from(User user) {
            return AdminUserResponse.builder()
                    .id(user.getId())
                    .email(user.getEmail())
                    .fullName(user.getFullName())
                    .phone(user.getPhone())
                    .status(user.getStatus().name())
                    .avatarUrl(user.getAvatarUrl())
                    .addressCount(user.getAddresses().size())
                    .build();
        }
    }

    @Data
    public static class AdminUserStatusUpdateRequest {
        @NotBlank
        private String status;
    }

    @Data
    public static class BatchSummaryRequest {
        @NotNull
        private List<String> userIds;
    }

    @Data
    @Builder
    public static class UserSummaryResponse {
        private String id;
        private String fullName;
        private String email;
        private String phone;
        private String avatarUrl;
        private String status;
        private String defaultAddress;

        private static UserSummaryResponse from(User user) {
            String address = user.getAddresses().stream()
                    .filter(Address::isDefaultAddress)
                    .findFirst()
                    .map(item -> item.getLine1() + ", " + item.getCity())
                    .orElse(null);
            return UserSummaryResponse.builder()
                    .id(user.getId())
                    .fullName(user.getFullName())
                    .email(user.getEmail())
                    .phone(user.getPhone())
                    .avatarUrl(user.getAvatarUrl())
                    .status(user.getStatus().name())
                    .defaultAddress(address)
                    .build();
        }
    }
}
