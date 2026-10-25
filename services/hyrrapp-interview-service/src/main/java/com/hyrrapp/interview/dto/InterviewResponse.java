package com.hyrrapp.interview.dto;

import com.hyrrapp.interview.entity.InterviewRound;
import com.hyrrapp.interview.entity.InterviewStatus;
import com.hyrrapp.interview.entity.InterviewType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewResponse {

    private Long id;
    private Long companyId;
    private Long workspaceId;
    private Long applicationId;
    private Long jobId;
    private Long candidateId;
    private InterviewRound round;
    private InterviewType interviewType;
    private InterviewStatus status;
    private String interviewTitle;
    private String description;
    private LocalDateTime scheduledAt;
    private Integer durationMinutes;
    private String timezone;
    private String location;
    private String meetingLink;
    private String meetingPlatform;
    private String keyFocusAreas;
    private String notes;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<InterviewParticipantResponse> participants;
    private List<InterviewEvaluationResponse> evaluations;
}
