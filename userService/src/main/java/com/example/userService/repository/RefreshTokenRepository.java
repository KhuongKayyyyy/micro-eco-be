package com.example.userService.repository;

import com.example.userService.entity.RefreshTokenRecord;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface RefreshTokenRepository extends MongoRepository<RefreshTokenRecord, String> {

    List<RefreshTokenRecord> findByUserIdAndRevokedFalse(String userId);
}
