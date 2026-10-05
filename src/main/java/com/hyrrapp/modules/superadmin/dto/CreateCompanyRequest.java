package com.hyrrapp.modules.superadmin.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCompanyRequest {

    @NotBlank(message = "Company name is required")
    private String name;

    private String displayName;
    private String website;
    private String domain;

    @NotBlank(message = "Industry is required")
    private String industry;

    private String companyType;
    private Integer foundedYear;

    @NotBlank(message = "Company size is required")
    private String companySize;

    @NotBlank(message = "Company email is required")
    @Email(message = "Invalid email format")
    private String email;

    private String phone;
    private String alternateEmail;
    private String alternatePhone;

    private String address;
    private String country;
    private String state;
    private String city;
    private String postalCode;

    private String description;

    private String contactPersonName;
    private String contactJobTitle;

    @Email(message = "Invalid contact email format")
    private String contactEmail;

    private String contactPhone;
    private Boolean sendDirectMessage;

    private String onboardingSource;
    private String tags;
    private String adminNotes;

    private String legalRegisteredName;
    private String businessRegistrationNo;
    private String taxIdEin;
    private Boolean verificationRequired;

    private String subscriptionPlan;
    private Integer jobPostingQuota;
    private Integer employerSeatsQuota;
    private Boolean allowJobPostings;
    private Boolean sendWelcomeEmail;

    private String status;
    private String verification;
}
