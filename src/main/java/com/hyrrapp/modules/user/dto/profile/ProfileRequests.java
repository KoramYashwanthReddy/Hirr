package com.hyrrapp.modules.user.dto.profile;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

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

        @Size(max = 100, message = "Country must not exceed 100 characters")
        private String country;

        @Size(max = 100, message = "State must not exceed 100 characters")
        private String state;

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
        private java.util.Set<String> desiredJobTitles;
        private java.util.Set<String> workModes;
        private java.util.Set<String> preferredLocations;
        private java.util.Set<String> employmentTypes;
        private String careerObjective;
        private String targetIndustry;
        private String preferredSeniority;
        private Boolean willingToRelocate;
        private String workAuthorization;
        private java.math.BigDecimal salaryMin;
        private java.math.BigDecimal salaryMax;
        private String salaryCurrency;
        private String compensationPeriod;
        private String expectedSalary;
        private Boolean preferNotToSpecifySalary;
        private String noticePeriod;
        private String startDate;
        private String jobSearchStatus;
        private String visibility;
        private String recruiterAvailability;
        private String preferredContactMethod;
        private String availableTimeWindow;
        private String timeZone;
        private String contactPhone;
        private String availabilityNotes;
        private java.util.List<String> careerGoals;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CareerPreferencesRequest {
        private String careerObjective;
        private String jobCategory;
        private java.util.Set<String> targetJobTitles;
        private String targetIndustry;
        private String preferredSeniority;
        private java.util.List<String> careerGoals;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobCharacteristicsRequest {
        private java.util.Set<String> employmentTypes;
        private java.util.Set<String> workModes;
        private java.util.Set<String> preferredLocations;
        private Boolean willingToRelocate;
        private String workAuthorization;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CompensationPreferencesRequest {
        private java.math.BigDecimal salaryMin;
        private java.math.BigDecimal salaryMax;
        private String salaryCurrency;
        private String compensationPeriod;
        private String expectedSalary;
        private Boolean preferNotToSpecifySalary;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AvailabilityPreferencesRequest {
        private String jobSearchStatus;
        private String noticePeriod;
        private String startDate;
        private String recruiterAvailability;
        private String availabilityBadge;
        private String availabilityNotes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecruiterContactPreferencesRequest {
        private Boolean recruiterSignal;
        private String recruiterAvailability;
        private String preferredContactMethod;
        private String availableTimeWindow;
        private String timeZone;
        private String contactPhone;
        private String visibility;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OpenWorkRequest {
        @Size(max = 255, message = "Job titles must not exceed 255 characters")
        private String jobTitles;

        @Size(max = 100, message = "Location types must not exceed 100 characters")
        private String locationTypes;

        @Size(max = 255, message = "Preferred locations must not exceed 255 characters")
        private String preferredLocations;

        @Size(max = 50, message = "Start date must not exceed 50 characters")
        private String startDate;

        @Size(max = 100, message = "Job types must not exceed 100 characters")
        private String jobTypes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CustomUrlRequest {
        @NotBlank(message = "Custom URL slug is required")
        @Size(min = 3, max = 100, message = "Custom URL must be between 3 and 100 characters")
        @Pattern(regexp = "^[a-zA-Z0-9_-]+$", message = "Custom URL may only contain alphanumeric characters, underscores, and hyphens")
        private String customUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CausesRequest {
        @Size(max = 50, message = "Maximum of 50 causes allowed")
        private List<@Size(max = 100, message = "Cause name must not exceed 100 characters") String> causes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PhotoRequest {
        @Size(max = 2048, message = "Photo URL must not exceed 2048 characters")
        private String photoUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CoverPhotoRequest {
        @Size(max = 2048, message = "Cover photo URL must not exceed 2048 characters")
        private String coverPhotoUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InitialProfileRequest {
        @NotBlank(message = "First name is required")
        @Size(max = 50, message = "First name must not exceed 50 characters")
        private String firstName;

        @NotBlank(message = "Last name is required")
        @Size(max = 50, message = "Last name must not exceed 50 characters")
        private String lastName;

        @Size(max = 255, message = "Headline must not exceed 255 characters")
        private String headline;

        @Size(max = 4000, message = "Bio must not exceed 4000 characters")
        private String bio;

        @Size(max = 30, message = "Phone must not exceed 30 characters")
        private String phone;

        @Size(max = 100, message = "Country must not exceed 100 characters")
        private String country;

        @Size(max = 100, message = "City must not exceed 100 characters")
        private String city;

        @Size(max = 50, message = "Current status must not exceed 50 characters")
        private String currentStatus;
    }
}
