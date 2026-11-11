package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Diagnostic request payload for live referral request validation testing (Module 04).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralPayloadValidationRequest {

    @NotBlank(message = "Referrer user ID is mandatory")
    private String referrerUserId;

    @NotBlank(message = "Candidate email address is mandatory")
    @Email(message = "Candidate email must be a valid RFC-5322 format")
    private String candidateEmail;

    @NotBlank(message = "Target job vacancy ID is mandatory")
    private String jobId;

    @Size(min = 2, max = 100, message = "Candidate full name must be between 2 and 100 characters")
    private String candidateName;

    @Pattern(
            regexp = "^(EMPLOYEE|ALUMNI|AGENCY|PARTNER|PUBLIC)$",
            message = "Attribution channel must be one of: EMPLOYEE, ALUMNI, AGENCY, PARTNER, PUBLIC"
    )
    private String attributionChannel;
}

