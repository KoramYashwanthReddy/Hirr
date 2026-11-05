package com.hyrrapp.notification.email;

import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailRenderRequest {

    private String templateId;
    private String templateVersion;
    private String locale;
    private String timeZone;
    private NotificationType notificationType;
    private CommunicationPurpose communicationPurpose;

    private String recipientName;
    private String subject;
    private String title;
    private String preheader;
    private String message;
    private String statusBadgeLabel;
    private String statusBadgeTone; // SUCCESS, WARNING, DANGER, INFO, NEUTRAL
    private String securityCallout;

    private Map<String, String> metadataItems;
    private String primaryCtaLabel;
    private String primaryCtaUrl;
    private String secondaryLinkLabel;
    private String secondaryLinkUrl;
    private String referenceCode;
    private Instant eventTimestamp;

    /**
     * Additional template-specific typed variables (e.g., companyName, jobTitle, interviewDate, stageName).
     */
    private Map<String, Object> variables;
}

