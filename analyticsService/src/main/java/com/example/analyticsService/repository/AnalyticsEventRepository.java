package com.example.analyticsService.repository;

import com.example.analyticsService.entity.AnalyticsEvent;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface AnalyticsEventRepository extends MongoRepository<AnalyticsEvent, String> {

    List<AnalyticsEvent> findByTypeIgnoreCase(String type);

    List<AnalyticsEvent> findByProductId(String productId);
}
