package com.hyrrapp.modules.interviewer.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InterviewerJobContextDto {
    private Long jobId;
    private String title;
    private String subtitle;
    private String department;
    private String employmentType;
    private String location;
    private String experienceLevel;
    private String description;
    private String responsibilities;
    private List<String> skills;
    private String companyName;
    private Integer openingsCount;
    private String interviewStage;
    private List<String> evaluationCriteria;
}
