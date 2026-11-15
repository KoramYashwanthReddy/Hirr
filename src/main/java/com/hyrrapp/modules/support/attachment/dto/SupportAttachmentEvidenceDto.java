package com.hyrrapp.modules.support.attachment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAttachmentEvidenceDto {
    private String evidenceId;
    private String attachmentId;
    private String ticketReference;
    private Integer contentVersion;
    private String eventType;
    private Instant eventTimestamp;
    private String actorType;
    private Long actorUserId;
    private String actorEmail;
    private String actorName;
    private String actorRole;
    private String correlationId;
    private String reasonCode;
    private String expectedChecksum;
    private String observedChecksum;
    private String retentionPolicyId;
    private Instant retentionDeadline;
    private String outcome;
    private String details;
    private Instant createdAt;
}
