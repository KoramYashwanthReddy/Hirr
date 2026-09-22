package com.hyrrapp.modules.user.dto.onboarding;

import com.hyrrapp.modules.user.entity.OnboardingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OnboardingStatusResponse {

    private OnboardingStatus status;
    private int currentStep;
    private Set<String> completedSteps;
    private LocalDateTime completedAt;
    private int profileCompletionPercentage;

    public boolean isCompleted() {
        return status == OnboardingStatus.COMPLETED;
    }

    // Persisted snapshots for resume-safe UI
    private AboutYouDto aboutYou;
    private ExperienceDto experience;
    private List<String> skills;
    private JobPreferencesDto jobPreferences;
    private List<String> careerGoals;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AboutYouDto {
        private String firstName;
        private String lastName;
        private String country;
        private String state;
        private String city;
        private String currentStatus;
        private String headline;
        private String profilePhotoUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExperienceDto {
        private String experienceLevel;
        private String currentJobTitle;
        private String currentCompany;
        private BigDecimal yearsOfExperience;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobPreferencesDto {
        private List<String> desiredJobTitles;
        private String jobCategory;
        private List<String> workModes;
        private List<String> preferredLocations;
        private List<String> employmentTypes;
        private BigDecimal salaryMin;
        private BigDecimal salaryMax;
        private String salaryCurrency;
        private Boolean preferNotToSpecifySalary;
    }
}
