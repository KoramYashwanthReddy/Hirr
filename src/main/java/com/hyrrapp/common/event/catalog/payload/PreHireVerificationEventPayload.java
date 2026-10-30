package com.hyrrapp.common.event.catalog.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Canonical payload contract for recruitment pre-hire verification and hiring confirmation events:
 * - "pre.hire.verification.initiated"
 * - "pre.hire.evidence.submitted"
 * - "pre.hire.verification.completed"
 * - "final.hiring.confirmed"
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PreHireVerificationEventPayload {
    private Long workflowId;
    private Long applicationId;
    private Long companyId;
    private Long candidateUserId;
    private String workflowStatus;
    private Long caseId;
    private String verificationStatus;
    private Long actorUserId;
    private Instant targetStartDate;
    private Instant occurredAt;
}

