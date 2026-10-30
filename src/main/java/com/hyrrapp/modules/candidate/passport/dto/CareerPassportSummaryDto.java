package com.hyrrapp.modules.candidate.passport.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.candidate.dto.CandidateProfileDto;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CareerPassportSummaryDto {

    private Long userId;
    private Long candidateId;
    private CandidateProfileDto profile;
    private ProfileCompletionResponse completeness;

    // Application Kit Elements
    private List<CandidateResumeDto> resumes;
    private List<CandidateCoverLetterDto> coverLetters;
    private List<CandidateReusableAnswerDto> reusableAnswers;

    // Kit Metrics
    private int totalResumes;
    private int totalCoverLetters;
    private int totalReusableAnswers;
    private boolean hasDefaultResume;
    private boolean hasDefaultCoverLetter;

    // Privacy and Status
    private String visibility;
    private LocalDateTime lastUpdated;
}

