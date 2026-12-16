package com.example.notificationService.repository;

import com.example.notificationService.entity.NotificationMessage;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface NotificationMessageRepository extends MongoRepository<NotificationMessage, String> {
}
