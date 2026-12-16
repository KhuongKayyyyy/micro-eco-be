package com.example.reviewService.repository;

import com.example.reviewService.entity.ReviewRecord;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ReviewRecordRepository extends MongoRepository<ReviewRecord, String> {

    List<ReviewRecord> findByProductId(String productId);

    boolean existsByProductIdAndUserId(String productId, String userId);
}
