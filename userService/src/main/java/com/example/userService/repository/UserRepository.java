package com.example.userService.repository;

import com.example.userService.entity.User;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface UserRepository extends MongoRepository<User, String> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByRefreshToken(String refreshToken);

    boolean existsByEmailIgnoreCase(String email);
}
