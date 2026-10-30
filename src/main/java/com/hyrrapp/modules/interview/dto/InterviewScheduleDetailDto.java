package com.hyrrapp.modules.interview.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewScheduleDetailDto {

    private Long interviewId;
    private Long applicationId;
    private Long companyId;
    private String candidateName;
    private String candidateEmail;
    private String jobTitle;
    private String roundName;
    private InterviewRound round;
    private InterviewType interviewType;
    private InterviewStatus status;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime scheduledAt;

    private Integer durationMinutes;
    private String timezone;

    private String localTimeCandidate;
    private String localTimeInterviewer;
    private String localTimeRecruiter;

    private String location;
    private String meetingLink;
    private String meetingPlatform;
    private String cancellationReason;
    private String notes;

    @Builder.Default
    private List<InterviewAssignmentDto> assignedInterviewers = new ArrayList<>();
}

