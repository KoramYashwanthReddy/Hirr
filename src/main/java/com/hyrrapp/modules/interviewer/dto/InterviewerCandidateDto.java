package com.hyrrapp.modules.interviewer.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InterviewerCandidateDto {
    private Long id; // candidate user id
    private Long candidateId;
    private String name;
    private String email;
    private String position;
    private String experience;
    private String location;
    private String round;
    private String date;
    private String time;
    private String status;
    private Long interviewId;
    private Long applicationId;
}
