package com.hyrrapp.notification.workflow;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Module 20: Typed request contract for triggering an authentication, account recovery,
 * recruitment, or administrative email workflow.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailWorkflowTriggerRequest {

    @NotBlank(message = "workflowOrEventType is required")
    private String workflowOrEventType;

    private String eventId;

    private String idempotencyKey;

    private String correlationId;

    private Long tenantId;

    private Long recipientUserId;

    private String recipientEmail;

    private String recipientName;

    private String recipientRole;

    @Builder.Default
    private String locale = "en";

    private Long relatedResourceId;

    private String aggregateId;

    private Long aggregateVersion;

    private String previousState;

    private String newState;

    private String scheduledTimeIso;

    private String timezone;

    /**
     * Optional raw request host header supplied by callers; the workflow engine
     * explicitly ignores untrusted host headers when constructing security links.
     */
    private String untrustedHostHeader;

    /**
     * Structured workflow variables (e.g., jobTitle, companyName, interviewFormat,
     * verificationStage, actionReason, etc.). Confidential internal fields are
     * automatically stripped before template rendering or persistence.
     */
    private Map<String, String> variables;
}

