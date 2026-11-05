package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.notification.entity.FailureClassification;
import com.hyrrapp.notification.entity.ScheduledJob;
import com.hyrrapp.notification.entity.ScheduledJobStatus;
import com.hyrrapp.notification.entity.ScheduledJobType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Module 24: Response representation for scheduled background jobs.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ScheduledJobResponse {

    private Long id;
    private String jobKey;
    private ScheduledJobType jobType;
    private Long tenantId;
    private Long recipientId;
    private String maskedRecipientEmail;
    private String businessEntityId;
    private String businessEntityType;
    private LocalDateTime scheduledTime;
    private ScheduledJobStatus status;
    private int attemptCount;
    private int maxAttempts;
    private LocalDateTime nextAttemptTime;
    private String leaseOwner;
    private LocalDateTime leaseExpiresAt;
    private Long fencingToken;
    private String idempotencyKey;
    private String correlationId;
    private String payload;
    private String lastError;
    private FailureClassification lastErrorCategory;
    private boolean escalated;
    private int escalationLevel;
    private LocalDateTime escalatedAt;
    private LocalDateTime completedAt;
    private LocalDateTime cancelledAt;
    private String cancelledBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ScheduledJobResponse fromEntity(ScheduledJob job) {
        if (job == null) return null;
        return ScheduledJobResponse.builder()
                .id(job.getId())
                .jobKey(job.getJobKey())
                .jobType(job.getJobType())
                .tenantId(job.getTenantId())
                .recipientId(job.getRecipientId())
                .maskedRecipientEmail(maskEmail(job.getRecipientEmail()))
                .businessEntityId(job.getBusinessEntityId())
                .businessEntityType(job.getBusinessEntityType())
                .scheduledTime(job.getScheduledTime())
                .status(job.getStatus())
                .attemptCount(job.getAttemptCount())
                .maxAttempts(job.getMaxAttempts())
                .nextAttemptTime(job.getNextAttemptTime())
                .leaseOwner(job.getLeaseOwner())
                .leaseExpiresAt(job.getLeaseExpiresAt())
                .fencingToken(job.getFencingToken())
                .idempotencyKey(job.getIdempotencyKey())
                .correlationId(job.getCorrelationId())
                .payload(job.getPayload())
                .lastError(job.getLastError())
                .lastErrorCategory(job.getLastErrorCategory())
                .escalated(job.isEscalated())
                .escalationLevel(job.getEscalationLevel())
                .escalatedAt(job.getEscalatedAt())
                .completedAt(job.getCompletedAt())
                .cancelledAt(job.getCancelledAt())
                .cancelledBy(job.getCancelledBy())
                .createdAt(job.getCreatedAt())
                .updatedAt(job.getUpdatedAt())
                .build();
    }

    private static String maskEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) {
            return email;
        }
        int atIndex = email.indexOf('@');
        String name = email.substring(0, atIndex);
        String domain = email.substring(atIndex);
        if (name.length() <= 2) {
            return name.charAt(0) + "***" + domain;
        }
        return name.charAt(0) + "***" + name.charAt(name.length() - 1) + domain;
    }
}

