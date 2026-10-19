package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TeamWorkloadResponse {

    private Long companyId;
    private String companyName;

    private LocalDateTime start;
    private LocalDateTime end;

    private int totalTeamInterviews;
    private int totalInterviewsScheduled;
    private int totalInterviewMinutes;
    private int totalInterviewers;
    private int conflictCount;

    @Builder.Default
    private List<InterviewerWorkloadDto> interviewers = new ArrayList<>();
}
