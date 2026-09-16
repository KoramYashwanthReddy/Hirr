package com.hyrrapp.modules.interview.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SchedulableApplicationResponse {
    private Long applicationId;
    private Long candidateId;
    private String candidateName;
    private String candidateEmail;
    private String candidatePhone;
    private String candidateLocation;
    private String candidateInitials;
    private String candidateAvatarColor;
    private String status;
    private String jobTitle;
    private String jobCode;
    private String companyName;
    private String experience;
    private String education;
    private String appliedDate;
    private Integer aiMatchScore;
    private String resumeUrl;
}
