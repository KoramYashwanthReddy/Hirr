package com.hyrrapp.common.event.catalog.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Payload contract for "interview.scheduled" (EVT-INT-001).
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InterviewScheduledPayload {
    private Long interviewId;
    private Long applicationId;
    private Long candidateUserId;
    private Instant scheduledStartTime;
    private Instant scheduledEndTime;
    private String meetingLink;
    @Builder.Default
    private List<Long> interviewerUserIds = new ArrayList<>();
    private Long createdByUserId;
}
