package com.example.analyticsService.repository;

import com.example.analyticsService.entity.ProductSnapshot;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface ProductSnapshotRepository extends MongoRepository<ProductSnapshot, String> {

    Optional<ProductSnapshot> findByProductId(String productId);
}
