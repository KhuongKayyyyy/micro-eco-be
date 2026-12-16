package com.example.notificationService.repository;

import com.example.notificationService.entity.NotificationTemplate;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface NotificationTemplateRepository extends MongoRepository<NotificationTemplate, String> {
}
