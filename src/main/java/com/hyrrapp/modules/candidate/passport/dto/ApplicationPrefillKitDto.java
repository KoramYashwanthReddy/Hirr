package com.hyrrapp.modules.candidate.passport.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApplicationPrefillKitDto {

    private Long jobId;
    private String jobTitle;
    private String companyName;
    private String location;
    private String employmentType;

    // Candidate Snapshot Info
    private Long userId;
    private String fullName;
    private String email;
    private String phone;
    private String city;
    private String headline;
    private String professionalSummary;
    private String currentJobTitle;
    private Integer totalYearsOfExperience;

    // Document & Resume Kit
    private List<CandidateResumeDto> availableResumes;
    private Long selectedResumeId;
    private List<CandidateCoverLetterDto> availableCoverLetters;
    private Long selectedCoverLetterId;
    private String selectedCoverLetterContent;
    private List<CandidateResumeDto> supportingDocuments;

    // Prefilled Form Answers & Validation
    private Long formVersionId;
    private Map<String, Object> prefilledAnswers;
    private List<String> missingRequiredFields;

    // Explicit Sharing Consent Disclosure
    private String consentDisclosure;
    private boolean eligibleToApply;
    private String eligibilityReason;
}

