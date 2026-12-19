package com.example.userService.service;

import com.example.shared.exception.ConflictException;
import com.example.shared.exception.UnauthorizedException;
import com.example.shared.exception.ValidationException;
import com.example.userService.entity.Address;
import com.example.userService.entity.AddressType;
import com.example.userService.entity.RefreshTokenRecord;
import com.example.userService.entity.User;
import com.example.userService.entity.UserStatus;
import com.example.userService.repository.RefreshTokenRepository;
import com.example.userService.repository.UserRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.groups.Default;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
    private final JwtService jwtService = new JwtService("unit-test-secret-unit-test-secret-0123456789", 15, 7, 30);
    private final UserService userService = new UserService(userRepository, refreshTokenRepository, jwtService);

    private UserService.RegisterRequest registerRequest(String email) {
        UserService.RegisterRequest req = new UserService.RegisterRequest();
        req.setEmail(email);
        req.setPassword("secret123");
        req.setFullName("Test User");
        return req;
    }

    @Test
    void register_persistsUser_andReturnsTokens() {
        when(userRepository.findByEmailIgnoreCase("new@test.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserService.AuthResponse response = userService.register(registerRequest("new@test.com"));

        assertEquals("new@test.com", response.getEmail());
        assertNotNull(response.getAccessToken());
        assertNotNull(response.getRefreshToken());
        verify(userRepository, atLeastOnce()).save(any(User.class));
    }

    @Test
    void register_duplicateEmail_throwsConflict() {
        User existing = User.builder().id("1").email("dupe@test.com").status(UserStatus.ACTIVE).build();
        when(userRepository.findByEmailIgnoreCase("dupe@test.com")).thenReturn(Optional.of(existing));

        assertThrows(ConflictException.class, () -> userService.register(registerRequest("dupe@test.com")));
    }

    @Test
    void login_unknownEmail_throwsUnauthorized() {
        when(userRepository.findByEmailIgnoreCase("ghost@test.com")).thenReturn(Optional.empty());

        UserService.LoginRequest req = new UserService.LoginRequest();
        req.setEmail("ghost@test.com");
        req.setPassword("whatever");

        assertThrows(UnauthorizedException.class, () -> userService.login(req));
    }

    @Test
    void login_legacyPlainPassword_isRehashedAndIssuesJwt() {
        User legacy = User.builder().id("u1").email("old@test.com").password("secret123")
                .status(UserStatus.ACTIVE).build();
        when(userRepository.findByEmailIgnoreCase("old@test.com")).thenReturn(Optional.of(legacy));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserService.LoginRequest req = new UserService.LoginRequest();
        req.setEmail("old@test.com");
        req.setPassword("secret123");
        UserService.AuthResponse response = userService.login(req);

        assertTrue(legacy.getPassword().startsWith("$2"));
        assertEquals("USER", response.getRole());
        assertEquals(3, response.getAccessToken().split("\\.").length);
        assertEquals(900L, response.getExpiresIn());
    }

    @Test
    void login_wrongPassword_throwsUnauthorized() {
        User user = User.builder().id("u1").email("a@test.com").password("secret123")
                .status(UserStatus.ACTIVE).build();
        when(userRepository.findByEmailIgnoreCase("a@test.com")).thenReturn(Optional.of(user));

        UserService.LoginRequest req = new UserService.LoginRequest();
        req.setEmail("a@test.com");
        req.setPassword("nope");

        assertThrows(UnauthorizedException.class, () -> userService.login(req));
    }

    @Test
    void refresh_rotatesToken_andReuseOfRevokedTokenIsRejected() {
        String tokenId = "tok-1";
        String refresh = jwtService.createRefreshToken("u1", "USER", tokenId);
        RefreshTokenRecord record = RefreshTokenRecord.builder().id(tokenId).userId("u1").revoked(false).build();
        User user = User.builder().id("u1").status(UserStatus.ACTIVE).build();
        when(refreshTokenRepository.findById(tokenId)).thenReturn(Optional.of(record));
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));

        UserService.RefreshTokenRequest req = new UserService.RefreshTokenRequest();
        req.setRefreshToken(refresh);
        UserService.TokenResponse first = userService.refreshToken(req);

        assertNotNull(first.getAccessToken());
        assertTrue(record.isRevoked());
        assertThrows(UnauthorizedException.class, () -> userService.refreshToken(req));
    }

    @Test
    void refresh_withAccessToken_isRejected() {
        UserService.RefreshTokenRequest req = new UserService.RefreshTokenRequest();
        req.setRefreshToken(jwtService.createAccessToken("u1", "USER"));
        assertThrows(UnauthorizedException.class, () -> userService.refreshToken(req));
    }

    @Test
    void changePassword_revokesAllRefreshTokens() {
        User user = User.builder().id("u1").password("old-pass-1").status(UserStatus.ACTIVE).build();
        RefreshTokenRecord t1 = RefreshTokenRecord.builder().id("t1").userId("u1").revoked(false).build();
        RefreshTokenRecord t2 = RefreshTokenRecord.builder().id("t2").userId("u1").revoked(false).build();
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(refreshTokenRepository.findByUserIdAndRevokedFalse("u1")).thenReturn(List.of(t1, t2));

        UserService.UpdatePasswordRequest req = new UserService.UpdatePasswordRequest();
        req.setCurrentPassword("old-pass-1");
        req.setNewPassword("newpass123");
        userService.changePassword("u1", req);

        assertTrue(t1.isRevoked());
        assertTrue(t2.isRevoked());
        assertTrue(user.getPassword().startsWith("$2"));
    }

    @Test
    void updateAddress_unsettingCurrentDefault_isRejected() {
        Address a = Address.builder().id("a1").defaultAddress(true).build();
        User user = User.builder().id("u1").status(UserStatus.ACTIVE).addresses(new ArrayList<>(List.of(a))).build();
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));

        UserService.AddressRequest req = new UserService.AddressRequest();
        req.setDefaultAddress(false);

        assertThrows(ValidationException.class, () -> userService.updateAddress("u1", "a1", req));
    }

    @Test
    void updateAddress_settingDefault_keepsExactlyOneDefault() {
        Address a = Address.builder().id("a1").defaultAddress(true).build();
        Address b = Address.builder().id("a2").defaultAddress(false).build();
        User user = User.builder().id("u1").status(UserStatus.ACTIVE).addresses(new ArrayList<>(List.of(a, b))).build();
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserService.AddressRequest req = new UserService.AddressRequest();
        req.setDefaultAddress(true);
        req.setType(AddressType.OFFICE);
        UserService.AddressResponse response = userService.updateAddress("u1", "a2", req);

        assertEquals("OFFICE", response.getType());
        assertEquals(1, user.getAddresses().stream().filter(Address::isDefaultAddress).count());
        assertTrue(b.isDefaultAddress());
    }

    @Test
    void addAddress_defaultsTypeToHome() {
        User user = User.builder().id("u1").status(UserStatus.ACTIVE).addresses(new ArrayList<>()).build();
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserService.AddressRequest req = new UserService.AddressRequest();
        req.setRecipientName("A");
        req.setPhone("0912345678");
        req.setLine1("1 Street");
        req.setCity("Hanoi");

        UserService.AddressResponse response = userService.addAddress("u1", req);
        assertEquals("HOME", response.getType());
        assertTrue(response.getDefaultAddress());
    }

    @Test
    void removeAvatar_clearsUrl() {
        User user = User.builder().id("u1").avatarUrl("https://x/y.png").status(UserStatus.ACTIVE).build();
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));

        userService.removeAvatar("u1");

        assertNull(user.getAvatarUrl());
        verify(userRepository).save(user);
    }

    @Test
    void requestValidation_rejectsBadFormats() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        UserService.UpdateMeRequest me = new UserService.UpdateMeRequest();
        me.setEmail("not-an-email");
        me.setPhone("12345");
        assertEquals(2, validator.validate(me).size());
        me.setEmail("ok@test.com");
        me.setPhone("+84912345678");
        assertTrue(validator.validate(me).isEmpty());

        UserService.UpdatePasswordRequest pw = new UserService.UpdatePasswordRequest();
        pw.setCurrentPassword("x");
        pw.setNewPassword("onlyletters");
        assertEquals(1, validator.validate(pw).size());
        pw.setNewPassword("abc12345");
        assertTrue(validator.validate(pw).isEmpty());

        UserService.UpdateAvatarRequest avatar = new UserService.UpdateAvatarRequest();
        avatar.setAvatarUrl("ftp://host/a.png");
        assertEquals(1, validator.validate(avatar).size());

        UserService.AddressRequest address = new UserService.AddressRequest();
        assertEquals(4, validator.validate(address, Default.class, UserService.OnCreate.class).size());
        assertTrue(validator.validate(address).isEmpty());
    }

    @Test
    void guestToken_hasGuestRole() {
        UserService.GuestTokenResponse guest = userService.guestToken();
        assertTrue(guest.getGuestId().startsWith("GUEST_"));
        assertEquals(30L * 24 * 3600, guest.getExpiresIn());
    }
}
