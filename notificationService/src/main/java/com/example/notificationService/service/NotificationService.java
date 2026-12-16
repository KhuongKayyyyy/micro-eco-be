package com.example.notificationService.service;

import com.example.notificationService.entity.NotificationChannel;
import com.example.notificationService.entity.NotificationMessage;
import com.example.notificationService.entity.NotificationStatus;
import com.example.notificationService.entity.NotificationTemplate;
import com.example.notificationService.repository.NotificationMessageRepository;
import com.example.notificationService.repository.NotificationTemplateRepository;
import com.example.shared.exception.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationTemplateRepository templateRepository;
    private final NotificationMessageRepository messageRepository;

    public NotificationMessageResponse sendEmail(@Valid SendNotificationRequest request) {
        return send(request, NotificationChannel.EMAIL);
    }

    public NotificationMessageResponse sendSms(@Valid SendNotificationRequest request) {
        return send(request, NotificationChannel.SMS);
    }

    public NotificationMessageResponse sendPush(@Valid SendNotificationRequest request) {
        return send(request, NotificationChannel.PUSH);
    }

    public RenderTemplateResponse renderTemplate(@Valid RenderTemplateRequest request) {
        NotificationTemplate template = findTemplate(request.getTemplateId());
        String rendered = render(template.getContent(), request.getVariables());
        return RenderTemplateResponse.builder()
                .templateId(template.getId())
                .renderedContent(rendered)
                .build();
    }

    public NotificationMessageResponse getStatus(String messageId) {
        return NotificationMessageResponse.from(findMessage(messageId));
    }

    public TemplateResponse createTemplate(@Valid TemplateRequest request) {
        NotificationTemplate template = NotificationTemplate.builder()
                .id(UUID.randomUUID().toString())
                .name(request.getName())
                .channel(request.getChannel())
                .subject(request.getSubject())
                .content(request.getContent())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        templateRepository.save(template);
        log.info("Created notification template {}", template.getId());
        return TemplateResponse.from(template);
    }

    public TemplateResponse updateTemplate(String templateId, @Valid TemplateRequest request) {
        NotificationTemplate template = findTemplate(templateId);
        template.setName(request.getName());
        template.setChannel(request.getChannel());
        template.setSubject(request.getSubject());
        template.setContent(request.getContent());
        template.setUpdatedAt(LocalDateTime.now());
        templateRepository.save(template);
        log.info("Updated notification template {}", template.getId());
        return TemplateResponse.from(template);
    }

    public List<TemplateResponse> listTemplates() {
        return templateRepository.findAll().stream().map(TemplateResponse::from).toList();
    }

    private NotificationMessageResponse send(SendNotificationRequest request, NotificationChannel channel) {
        NotificationMessage message = NotificationMessage.builder()
                .id(UUID.randomUUID().toString())
                .channel(channel)
                .to(request.getTo())
                .subject(request.getSubject())
                .content(request.getContent())
                .status(NotificationStatus.SENT)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        messageRepository.save(message);
        log.info("Created notification message {}", message.getId());
        return NotificationMessageResponse.from(message);
    }

    private NotificationTemplate findTemplate(String id) {
        return templateRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Template", id));
    }

    private NotificationMessage findMessage(String id) {
        return messageRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Message", id));
    }

    private String render(String content, Map<String, String> variables) {
        String result = content;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            result = result.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }
        return result;
    }

    @Data
    public static class SendNotificationRequest {
        @NotBlank
        private String to;
        private String subject;
        @NotBlank
        private String content;
    }

    @Data
    public static class RenderTemplateRequest {
        @NotBlank
        private String templateId;
        @NotNull
        private Map<String, String> variables;
    }

    @Data
    @Builder
    public static class RenderTemplateResponse {
        private String templateId;
        private String renderedContent;
    }

    @Data
    @Builder
    public static class NotificationMessageResponse {
        private String messageId;
        private String channel;
        private String to;
        private String subject;
        private String content;
        private String status;
        private LocalDateTime createdAt;

        private static NotificationMessageResponse from(NotificationMessage message) {
            return NotificationMessageResponse.builder()
                    .messageId(message.getId())
                    .channel(message.getChannel().name())
                    .to(message.getTo())
                    .subject(message.getSubject())
                    .content(message.getContent())
                    .status(message.getStatus().name())
                    .createdAt(message.getCreatedAt())
                    .build();
        }
    }

    @Data
    public static class TemplateRequest {
        @NotBlank
        private String name;
        @NotNull
        private NotificationChannel channel;
        private String subject;
        @NotBlank
        private String content;
    }

    @Data
    @Builder
    public static class TemplateResponse {
        private String id;
        private String name;
        private String channel;
        private String subject;
        private String content;
        private LocalDateTime createdAt;

        private static TemplateResponse from(NotificationTemplate template) {
            return TemplateResponse.builder()
                    .id(template.getId())
                    .name(template.getName())
                    .channel(template.getChannel().name())
                    .subject(template.getSubject())
                    .content(template.getContent())
                    .createdAt(template.getCreatedAt())
                    .build();
        }
    }
}
