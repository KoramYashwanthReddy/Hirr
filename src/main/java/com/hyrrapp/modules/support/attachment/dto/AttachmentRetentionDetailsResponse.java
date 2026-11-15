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
public class AttachmentRetentionDetailsResponse {
    private String attachmentId;
    private String ticketReference;
    private String policyId;
    private String policyName;
    private String policyScope;
    private Integer retentionDays;
    private String expiryAction;
    private Instant createdAt;
    private Instant retentionDeadline;
    private boolean expired;
    private boolean retentionHold;
    private String retentionHoldReason;
    private Long retentionHoldByUserId;
    private Instant retentionHoldAt;
    private boolean eligibleForDeletion;
    private String preservationNote;
}
