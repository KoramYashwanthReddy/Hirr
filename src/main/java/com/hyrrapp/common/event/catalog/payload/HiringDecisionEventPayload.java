package com.hyrrapp.common.event.catalog.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Canonical payload contract for recruitment hiring decision domain events:
 * - "hiring.decision.recorded"
 * - "hiring.decision.approved"
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class HiringDecisionEventPayload {
    private Long decisionId;
    private Long applicationId;
    private Long companyId;
    private String decisionType;
    private String decisionStatus;
    private Long actorUserId;
    private String actorRole;
    private Instant decisionTimestamp;
}

