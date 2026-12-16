package com.example.userService.service;

import com.example.shared.exception.ConflictException;
import com.example.shared.exception.UnauthorizedException;
import com.example.userService.entity.User;
import com.example.userService.entity.UserStatus;
import com.example.userService.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserService userService = new UserService(userRepository);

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
}
