package com.hyrrapp.modules.support.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DispatchNotificationRequest {

    @NotNull(message = "recipientId is required")
    private Long recipientId;

    private String recipientEmail;

    private Long companyId;

    @NotBlank(message = "category is required")
    private String category; // TICKET_LIFECYCLE, AUTOMATION_DISPATCH, etc.

    private String eventType;

    private String templateKey; // e.g. NOTIF-TMPL-TICKET-CREATED

    // Direct overrides if not using pre-baked template
    private String title;
    private String content;

    private Map<String, Object> templateVariables;

    private String correlationId;
}

