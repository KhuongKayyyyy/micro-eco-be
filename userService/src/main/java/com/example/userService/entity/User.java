package com.example.userService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "users")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    private String id;

    @Indexed(unique = true)
    private String email;

    private String password;
    private String fullName;
    private String phone;
    private String avatarUrl;
    private UserStatus status;

    @Builder.Default
    private List<Address> addresses = new ArrayList<>();

    private String refreshToken;
    /** USER (default when null) or ADMIN. */
    private String role;
    private String otp;
    private LocalDateTime otpExpiresAt;
    private Boolean otpVerified;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
