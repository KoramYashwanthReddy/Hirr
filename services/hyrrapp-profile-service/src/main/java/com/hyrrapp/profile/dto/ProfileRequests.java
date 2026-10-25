package com.hyrrapp.profile.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Set;

public class ProfileRequests {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HeaderIntroRequest {
        @NotBlank(message = "First name is required")
        @Size(max = 50, message = "First name must not exceed 50 characters")
        private String firstName;

        @NotBlank(message = "Last name is required")
        @Size(max = 50, message = "Last name must not exceed 50 characters")
        private String lastName;

        @Size(max = 50, message = "Additional name must not exceed 50 characters")
        private String additionalName;

        @Size(max = 50, message = "Pronouns must not exceed 50 characters")
        private String pronouns;

        @Size(max = 255, message = "Headline must not exceed 255 characters")
        private String headline;

        @Size(max = 100, message = "Current position must not exceed 100 characters")
        private String currentPosition;

        @Size(max = 100, message = "Industry must not exceed 100 characters")
        private String industry;

        @NotBlank(message = "Country is required")
        @Size(max = 100, message = "Country must not exceed 100 characters")
        private String country;

        @NotBlank(message = "State is required")
        @Size(max = 100, message = "State must not exceed 100 characters")
        private String state;

        @NotBlank(message = "City is required")
        @Size(max = 100, message = "City must not exceed 100 characters")
        private String city;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AboutRequest {
        @Size(max = 4000, message = "About summary must not exceed 4000 characters")
        private String aboutSummary;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ContactInfoRequest {
        @Size(max = 30, message = "Phone number must not exceed 30 characters")
        private String phone;

        @Size(max = 20, message = "Phone type must not exceed 20 characters")
        private String phoneType;

        @Size(max = 255, message = "Address must not exceed 255 characters")
        private String address;

        @Size(max = 20, message = "Birthday month must not exceed 20 characters")
        private String birthdayMonth;

        @Size(max = 10, message = "Birthday day must not exceed 10 characters")
        private String birthdayDay;

        @Size(max = 255, message = "Website URL must not exceed 255 characters")
        private String websiteUrl;

        @Size(max = 50, message = "Website type must not exceed 50 characters")
        private String websiteType;

        @Size(max = 100, message = "Instant messaging handle must not exceed 100 characters")
        private String instantMessaging;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PreferencesRequest {
        private Boolean publicVisibility;
        private Boolean shareUpdates;
        private Boolean recruiterSignal;

        private String jobCategory;
        private Set<String> desiredJobTitles;
        private Set<String> workModes;
        private Set<String> preferredLocations;
        private Set<String> employmentTypes;
        private String careerObjective;
        private String targetIndustry;
        private String preferredSeniority;
        private Boolean willingToRelocate;
        private String workAuthorization;
        private BigDecimal salaryMin;
        private BigDecimal salaryMax;
        private String salaryCurrency;
        private String compensationPeriod;
        private String expectedSalary;
        private Boolean preferNotToSpecifySalary;
        private String noticePeriod;
        private String startDate;
        private String visibility;
        private String recruiterAvailability;
        private String preferredContactMethod;
        private String availableTimeWindow;
        private String timeZone;
        private String contactPhone;
        private String availabilityNotes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PhotoRequest {
        private String photoUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VisibilityRequest {
        @NotNull(message = "publicVisibility must not be null")
        private Boolean publicVisibility;
    }
}
