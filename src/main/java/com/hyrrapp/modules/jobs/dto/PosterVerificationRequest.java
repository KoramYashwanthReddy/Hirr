package com.hyrrapp.modules.jobs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PosterVerificationRequest {

    @NotBlank(message = "Professional title is required")
    @Size(max = 150, message = "Professional title cannot exceed 150 characters")
    private String professionalTitle;

    @Size(max = 150, message = "Organization name cannot exceed 150 characters")
    private String organizationOrBusinessName;

    @Size(max = 255, message = "Website URL cannot exceed 255 characters")
    private String websiteUrl;

    @Size(max = 255, message = "LinkedIn URL cannot exceed 255 characters")
    private String linkedinUrl;

    @NotBlank(message = "Verification method is required")
    @Size(max = 50, message = "Verification method cannot exceed 50 characters")
    private String verificationMethod;

    @Size(max = 150, message = "Work email cannot exceed 150 characters")
    private String workEmail;

    @Size(max = 255, message = "Identity proof reference cannot exceed 255 characters")
    private String identityProofReference;

    @Size(max = 2000, message = "Submission notes cannot exceed 2000 characters")
    private String submissionNotes;
}
