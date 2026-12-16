package com.example.notificationService.controller;

import com.example.notificationService.service.NotificationService;
import com.example.notificationService.service.NotificationService.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService notificationService;

    @PostMapping("/internal/v1/notifications/send-email")
    public NotificationMessageResponse sendEmail(@RequestBody @Valid SendNotificationRequest request) {
        return notificationService.sendEmail(request);
    }

    @PostMapping("/internal/v1/notifications/send-sms")
    public NotificationMessageResponse sendSms(@RequestBody @Valid SendNotificationRequest request) {
        return notificationService.sendSms(request);
    }

    @PostMapping("/internal/v1/notifications/send-push")
    public NotificationMessageResponse sendPush(@RequestBody @Valid SendNotificationRequest request) {
        return notificationService.sendPush(request);
    }

    @PostMapping("/internal/v1/notifications/templates/render")
    public RenderTemplateResponse renderTemplate(@RequestBody @Valid RenderTemplateRequest request) {
        return notificationService.renderTemplate(request);
    }

    @GetMapping("/internal/v1/notifications/{messageId}/status")
    public NotificationMessageResponse getStatus(@PathVariable String messageId) {
        return notificationService.getStatus(messageId);
    }

    @PostMapping("/api/v1/admin/notification-templates")
    public TemplateResponse createTemplate(@RequestBody @Valid TemplateRequest request) {
        return notificationService.createTemplate(request);
    }

    @PutMapping("/api/v1/admin/notification-templates/{templateId}")
    public TemplateResponse updateTemplate(@PathVariable String templateId,
                                           @RequestBody @Valid TemplateRequest request) {
        return notificationService.updateTemplate(templateId, request);
    }

    @GetMapping("/api/v1/admin/notification-templates")
    public List<TemplateResponse> listTemplates() {
        return notificationService.listTemplates();
    }
}
