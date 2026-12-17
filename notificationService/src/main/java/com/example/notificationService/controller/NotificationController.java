package com.example.notificationService.controller;

import com.example.notificationService.service.NotificationService;
import com.example.notificationService.service.NotificationService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Notification", description = "Notification template management for admins. Sending endpoints are internal (service-to-service only, blocked by the API gateway).")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService notificationService;

    @Tag(name = "Internal - Notification", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Send an email", description = "Service-to-service only, blocked by the API gateway.")
    @ApiResponse(responseCode = "400", description = "Validation failed (to and content are required)")
    @PostMapping("/internal/v1/notifications/send-email")
    public NotificationMessageResponse sendEmail(@RequestBody @Valid SendNotificationRequest request) {
        return notificationService.sendEmail(request);
    }

    @Tag(name = "Internal - Notification", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Send an SMS", description = "Service-to-service only, blocked by the API gateway.")
    @ApiResponse(responseCode = "400", description = "Validation failed (to and content are required)")
    @PostMapping("/internal/v1/notifications/send-sms")
    public NotificationMessageResponse sendSms(@RequestBody @Valid SendNotificationRequest request) {
        return notificationService.sendSms(request);
    }

    @Tag(name = "Internal - Notification", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Send a push notification", description = "Service-to-service only, blocked by the API gateway.")
    @ApiResponse(responseCode = "400", description = "Validation failed (to and content are required)")
    @PostMapping("/internal/v1/notifications/send-push")
    public NotificationMessageResponse sendPush(@RequestBody @Valid SendNotificationRequest request) {
        return notificationService.sendPush(request);
    }

    @Tag(name = "Internal - Notification", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Render a template", description = "Service-to-service only, blocked by the API gateway. Fills a template with the given variables.")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "404", description = "Template not found")
    @PostMapping("/internal/v1/notifications/templates/render")
    public RenderTemplateResponse renderTemplate(@RequestBody @Valid RenderTemplateRequest request) {
        return notificationService.renderTemplate(request);
    }

    @Tag(name = "Internal - Notification", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Get delivery status of a message", description = "Service-to-service only, blocked by the API gateway.")
    @ApiResponse(responseCode = "404", description = "Message not found")
    @GetMapping("/internal/v1/notifications/{messageId}/status")
    public NotificationMessageResponse getStatus(@Parameter(description = "Notification message id") @PathVariable String messageId) {
        return notificationService.getStatus(messageId);
    }

    @Operation(summary = "Create a notification template (admin)", description = "ADMIN role required.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "400", description = "Validation failed (name, channel and content are required)")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @PostMapping("/api/v1/admin/notification-templates")
    public TemplateResponse createTemplate(@RequestBody @Valid TemplateRequest request) {
        return notificationService.createTemplate(request);
    }

    @Operation(summary = "Update a notification template (admin)", description = "ADMIN role required.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @ApiResponse(responseCode = "404", description = "Template not found")
    @PutMapping("/api/v1/admin/notification-templates/{templateId}")
    public TemplateResponse updateTemplate(@Parameter(description = "Template id") @PathVariable String templateId,
                                           @RequestBody @Valid TemplateRequest request) {
        return notificationService.updateTemplate(templateId, request);
    }

    @Operation(summary = "List notification templates (admin)", description = "ADMIN role required.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @GetMapping("/api/v1/admin/notification-templates")
    public List<TemplateResponse> listTemplates() {
        return notificationService.listTemplates();
    }
}
