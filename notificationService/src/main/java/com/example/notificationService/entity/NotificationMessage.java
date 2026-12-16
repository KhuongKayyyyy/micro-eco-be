package com.example.notificationService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "notification_messages")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationMessage {

    @Id
    private String id;

    private NotificationChannel channel;
    private String to;
    private String subject;
    private String content;
    private NotificationStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
