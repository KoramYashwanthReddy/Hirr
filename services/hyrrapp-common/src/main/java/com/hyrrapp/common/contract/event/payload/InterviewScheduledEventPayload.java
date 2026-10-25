package com.hyrrapp.common.contract.event.payload;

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
 * Payload for "interview.scheduled" Kafka domain event.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InterviewScheduledEventPayload {
    private Long interviewId;
    private Long applicationId;
    private Long jobId;
    private Long companyId;
    private Long candidateUserId;
    private Instant scheduledStartTime;
    private Instant scheduledEndTime;
    private String meetingLink;
    @Builder.Default
    private List<Long> interviewerUserIds = new ArrayList<>();
}
