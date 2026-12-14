package com.hyrrapp.modules.user.entity;

import com.hyrrapp.modules.auth.entity.User;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserJobPreference {

    private Long id;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    private String jobCategory;

    @Builder.Default
    private Set<String> desiredJobTitles = new HashSet<>();

    @Builder.Default
    private Set<String> workModes = new HashSet<>();

    @Builder.Default
    private Set<String> preferredLocations = new HashSet<>();

    @Builder.Default
    private Set<String> employmentTypes = new HashSet<>();

    private BigDecimal salaryMin;

    private BigDecimal salaryMax;

    private String salaryCurrency;

    @Builder.Default
    private boolean preferNotToSpecifySalary = false;

    private String noticePeriod;

    private String expectedSalary;

    private String startDate;

    @Builder.Default
    private String visibility = "everyone";

    private String careerObjective;

    private String targetIndustry;

    private String preferredSeniority;

    @Builder.Default
    private Boolean willingToRelocate = false;

    private String workAuthorization;

    @Builder.Default
    private String compensationPeriod = "ANNUAL";

    @Builder.Default
    private String recruiterAvailability = "OPEN";

    @Builder.Default
    private String preferredContactMethod = "EMAIL";

    private String availableTimeWindow;

    @Builder.Default
    private String timeZone = "Asia/Kolkata";

    private String contactPhone;

    private String availabilityNotes;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
