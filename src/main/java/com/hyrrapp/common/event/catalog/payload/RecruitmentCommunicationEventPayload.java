package com.hyrrapp.common.event.catalog.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Canonical payload contract for recruitment communication events:
 * - "recruitment.communication.sent"
 * - "recruitment.communication.delivered"
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecruitmentCommunicationEventPayload {
    private Long communicationId;
    private Long companyId;
    private Long applicationId;
    private Long recipientUserId;
    private String channel;
    private String status;
    private Integer attemptCount;
    private Long actorUserId;
    private Instant sentAt;
}

