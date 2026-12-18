package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import com.hyrrapp.common.validation.StrongPassword;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyRegistrationRequest {

    // Step 1: Owner Account
    @NotBlank(message = "First name is required")
    private String firstName;

    @NotBlank(message = "Last name is required")
    private String lastName;

    @NotBlank(message = "Work email is required")
    @Email(message = "Work email must be a valid email address")
    private String workEmail;

    private String verificationSessionToken;

    private String phone;

    @NotBlank(message = "Password is required")
    @Size(max = 512, message = "Password is too long")
    @StrongPassword
    private String password;

    @NotNull(message = "Terms acceptance is required")
    @AssertTrue(message = "Terms acceptance is required")
    private Boolean termsAccepted;

    // Step 2: Company Details
    @NotBlank(message = "Legal company name is required")
    private String legalName;

    private String displayName;

    @NotBlank(message = "Company website is required")
    @Size(max = 255, message = "Company website must not exceed 255 characters")
    @Pattern(regexp = "https?://[^\\s]+", message = "Company website must be a valid HTTP or HTTPS URL")
    private String website;

    private String businessEmailDomain;
    private String industry;
    private String companySize;
    private Integer foundedYear;
    private String country;
    private String state;
    private String city;
    private String postalCode;
    private String description;
    private String logoUrl;
    private String companyType;
    private String registrationNumber;
    private String taxId;

    // Step 3: Business Details
    private String annualHiringVolume;
    private String primaryHiringRegions;
    private Integer expectedRecruiters;
    private Integer expectedInterviewers;
}
