package com.hyrrapp.notification.delivery;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Module 21: Typed Email Delivery Request Contract.
 *
 * Separates notification intent creation and Module 18/19 template rendering
 * from external provider submission.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailDeliveryRequest {

    private String deliveryRequestId;

    private Long notificationId;

    private Long tenantId;

    private Long userId;

    @NotBlank(message = "recipientEmail is required")
    private String recipientEmail;

    /**
     * Optional requested sender identity. Must match the platform's approved
     * server-side sender allowlist; arbitrary caller-chosen From addresses are rejected.
     */
    private String requestedFromAddress;

    private String requestedFromName;

    private String requestedReplyToAddress;

    @NotBlank(message = "subject is required")
    private String subject;

    @NotBlank(message = "htmlBody is required")
    private String htmlBody;

    @NotBlank(message = "plainTextBody is required")
    private String plainTextBody;

    @Builder.Default
    private String locale = "en";

    private String templateId;

    private String templateVersion;

    private String emailType;

    private String correlationId;

    private String idempotencyKey;

    private Map<String, String> customHeaders;

    /**
     * Security control: any caller attempt to supply a client-side flag to enable
     * production sending or bypass sandbox recipient restrictions is explicitly rejected.
     */
    private Boolean clientOverrideDisableSandboxRestrictions;
}

