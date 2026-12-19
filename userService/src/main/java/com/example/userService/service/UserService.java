package com.example.userService.service;

import com.example.shared.exception.ConflictException;
import com.example.shared.exception.NotFoundException;
import com.example.shared.exception.UnauthorizedException;
import com.example.shared.exception.ValidationException;
import com.example.userService.entity.Address;
import com.example.userService.entity.AddressType;
import com.example.userService.entity.RefreshTokenRecord;
import com.example.userService.entity.User;
import com.example.userService.entity.UserStatus;
import com.example.userService.repository.RefreshTokenRepository;
import com.example.userService.repository.UserRepository;
import io.jsonwebtoken.Claims;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final String ROLE_USER = "USER";
    static final String EMAIL_REGEX = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";
    static final String VN_PHONE_REGEX = "^(0|\\+84)(3|5|7|8|9)\\d{8}$";
    static final String HTTP_URL_REGEX = "^https?://\\S+$";
    static final String PASSWORD_REGEX = "^(?=.*[A-Za-z])(?=.*\\d).{8,}$";
    static final String NOT_BLANK_REGEX = "^(?!\\s*$).+";

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthResponse register(@Valid RegisterRequest request) {
        ensureEmailAvailable(request.getEmail(), null);
        User user = User.builder()
                .id(UUID.randomUUID().toString())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName())
                .phone(request.getPhone())
                .status(UserStatus.ACTIVE)
                .role(ROLE_USER)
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
        if (!passwordMatches(user.getPassword(), request.getPassword())) {
            throw new UnauthorizedException("Invalid credentials");
        }
        ensureActive(user);
        if (!isBcrypt(user.getPassword())) {
            // transition: legacy plain-text password verified, store it hashed from now on
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        return issueTokens(user);
    }

    public TokenResponse refreshToken(@Valid RefreshTokenRequest request) {
        Claims claims = jwtService.parseRefreshToken(request.getRefreshToken());
        RefreshTokenRecord record = refreshTokenRepository.findById(claims.getId())
                .orElseThrow(() -> new UnauthorizedException("Refresh token is invalid"));
        if (record.isRevoked()) {
            // a rotated token was presented again: assume theft and drop every session of this user
            revokeAllTokens(record.getUserId());
            throw new UnauthorizedException("Refresh token has been revoked");
        }
        User user = userRepository.findById(record.getUserId())
                .orElseThrow(() -> new UnauthorizedException("Refresh token is invalid"));
        ensureActive(user);
        record.setRevoked(true);
        refreshTokenRepository.save(record);
        TokenPair pair = newTokenPair(user);
        return TokenResponse.builder()
                .accessToken(pair.accessToken())
                .refreshToken(pair.refreshToken())
                .expiresIn(jwtService.accessTtlSeconds())
                .build();
    }

    public void logout(@Valid RefreshTokenRequest request) {
        Claims claims = jwtService.parseRefreshToken(request.getRefreshToken());
        refreshTokenRepository.findById(claims.getId()).ifPresent(record -> {
            record.setRevoked(true);
            refreshTokenRepository.save(record);
        });
    }

    public GuestTokenResponse guestToken() {
        String guestId = "GUEST_" + UUID.randomUUID();
        return GuestTokenResponse.builder()
                .guestId(guestId)
                .accessToken(jwtService.createGuestToken(guestId))
                .expiresIn(jwtService.guestTtlSeconds())
                .build();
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
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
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

    public void removeAvatar(String userId) {
        User user = findUser(userId);
        user.setAvatarUrl(null);
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
    }

    public void changePassword(String userId, @Valid UpdatePasswordRequest request) {
        User user = findUser(userId);
        if (!passwordMatches(user.getPassword(), request.getCurrentPassword())) {
            throw new ValidationException("Current password is invalid");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
        revokeAllTokens(userId);
        log.info("Password changed for user {}; all refresh tokens revoked", userId);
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
                .type(request.getType() != null ? request.getType() : AddressType.HOME)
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
        if (request.getType() != null) {
            address.setType(request.getType());
        }
        if (Boolean.FALSE.equals(request.getDefaultAddress()) && address.isDefaultAddress()) {
            throw new ValidationException("Cannot unset the default address; set another address as default instead");
        }
        if (Boolean.TRUE.equals(request.getDefaultAddress())) {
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
        TokenPair pair = newTokenPair(user);
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
        return AuthResponse.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .role(roleOf(user))
                .accessToken(pair.accessToken())
                .refreshToken(pair.refreshToken())
                .expiresIn(jwtService.accessTtlSeconds())
                .build();
    }

    private TokenPair newTokenPair(User user) {
        String tokenId = jwtService.newTokenId();
        String role = roleOf(user);
        refreshTokenRepository.save(RefreshTokenRecord.builder()
                .id(tokenId)
                .userId(user.getId())
                .revoked(false)
                .createdAt(Instant.now())
                .expiresAt(jwtService.refreshExpiry())
                .build());
        return new TokenPair(
                jwtService.createAccessToken(user.getId(), role),
                jwtService.createRefreshToken(user.getId(), role, tokenId));
    }

    private void revokeAllTokens(String userId) {
        List<RefreshTokenRecord> active = refreshTokenRepository.findByUserIdAndRevokedFalse(userId);
        active.forEach(r -> r.setRevoked(true));
        refreshTokenRepository.saveAll(active);
    }

    private static String roleOf(User user) {
        return user.getRole() != null ? user.getRole() : ROLE_USER;
    }

    private static void ensureActive(User user) {
        if (user.getStatus() != null && user.getStatus() != UserStatus.ACTIVE) {
            throw new UnauthorizedException("Account is not active");
        }
    }

    private static boolean isBcrypt(String stored) {
        return stored != null && stored.matches("^\\$2[aby]\\$.*");
    }

    private boolean passwordMatches(String stored, String raw) {
        if (stored == null || raw == null) {
            return false;
        }
        if (isBcrypt(stored)) {
            return passwordEncoder.matches(raw, stored);
        }
        return MessageDigest.isEqual(stored.getBytes(StandardCharsets.UTF_8), raw.getBytes(StandardCharsets.UTF_8));
    }

    private record TokenPair(String accessToken, String refreshToken) {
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
        @Schema(description = "JWT access token, valid for 15 minutes")
        private String accessToken;
        @Schema(description = "Refresh token, valid for 7 days; rotated on every refresh")
        private String refreshToken;
        @Schema(description = "Access token lifetime in seconds")
        private Long expiresIn;
    }

    @Data
    @Builder
    public static class GuestTokenResponse {
        @Schema(description = "Generated guest identity id")
        private String guestId;
        @Schema(description = "JWT with role GUEST, valid for 30 days")
        private String accessToken;
        @Schema(description = "Guest token lifetime in seconds")
        private Long expiresIn;
    }

    @Data
    @Builder
    public static class AuthResponse {
        private String userId;
        private String email;
        private String fullName;
        @Schema(description = "User role: USER or ADMIN")
        private String role;
        @Schema(description = "JWT access token, valid for 15 minutes")
        private String accessToken;
        @Schema(description = "Refresh token, valid for 7 days; rotated on every refresh")
        private String refreshToken;
        @Schema(description = "Access token lifetime in seconds")
        private Long expiresIn;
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
        @Email(regexp = EMAIL_REGEX, message = "must be a valid email address")
        private String email;
        private String fullName;
        @Pattern(regexp = VN_PHONE_REGEX, message = "must be a valid Vietnamese phone number (e.g. 0912345678 or +84912345678)")
        private String phone;
    }

    @Data
    public static class UpdateAvatarRequest {
        @NotBlank
        @Size(max = 2048)
        @Pattern(regexp = HTTP_URL_REGEX, message = "must be an http(s) URL")
        private String avatarUrl;
    }

    @Data
    public static class UpdatePasswordRequest {
        @NotBlank
        private String currentPassword;
        @NotBlank
        @Pattern(regexp = PASSWORD_REGEX, message = "must be at least 8 characters and contain a letter and a digit")
        private String newPassword;
    }

    /** Validation group applied on address creation, where the core fields are required. */
    public interface OnCreate {
    }

    @Data
    public static class AddressRequest {
        @NotBlank(groups = OnCreate.class)
        @Pattern(regexp = NOT_BLANK_REGEX, message = "must not be blank")
        private String recipientName;
        @NotBlank(groups = OnCreate.class)
        @Pattern(regexp = VN_PHONE_REGEX, message = "must be a valid Vietnamese phone number (e.g. 0912345678 or +84912345678)")
        private String phone;
        @NotBlank(groups = OnCreate.class)
        @Pattern(regexp = NOT_BLANK_REGEX, message = "must not be blank")
        private String line1;
        private String ward;
        private String district;
        @NotBlank(groups = OnCreate.class)
        @Pattern(regexp = NOT_BLANK_REGEX, message = "must not be blank")
        private String city;
        private Boolean defaultAddress;
        @Schema(description = "HOME, OFFICE or OTHER; defaults to HOME on creation")
        private AddressType type;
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
        private String type;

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
                    .type((address.getType() != null ? address.getType() : AddressType.HOME).name())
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
