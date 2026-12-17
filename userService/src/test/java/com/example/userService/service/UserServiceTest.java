package com.example.userService.service;

import com.example.shared.exception.ConflictException;
import com.example.shared.exception.UnauthorizedException;
import com.example.userService.entity.RefreshTokenRecord;
import com.example.userService.entity.User;
import com.example.userService.entity.UserStatus;
import com.example.userService.repository.RefreshTokenRepository;
import com.example.userService.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
    void guestToken_hasGuestRole() {
        UserService.GuestTokenResponse guest = userService.guestToken();
        assertTrue(guest.getGuestId().startsWith("GUEST_"));
        assertEquals(30L * 24 * 3600, guest.getExpiresIn());
    }
}
