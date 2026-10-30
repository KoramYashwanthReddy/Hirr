package com.hyrrapp.modules.candidate.passport.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.candidate.dto.CandidateApplicationSummaryDto;
import com.hyrrapp.modules.candidate.dto.CandidatePrivacySettingsDto;
import com.hyrrapp.modules.candidate.dto.CandidateProfileDto;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CareerPassportExportDto {

    private Long userId;
    private String exportTimestamp;
    private String exportSchemaVersion;
    private String platform;

    // Profile Details
    private CandidateProfileDto profile;

    // Resumes & Documents
    private List<CandidateResumeDto> resumes;

    // Saved Cover Letters
    private List<CandidateCoverLetterDto> coverLetters;

    // Reusable Application Answers
    private List<CandidateReusableAnswerDto> reusableAnswers;

    // Historical Application Snapshots (Candidate Controlled)
    private List<CandidateApplicationSummaryDto> submittedApplications;

    // Privacy Settings
    private CandidatePrivacySettingsDto privacySettings;
}

