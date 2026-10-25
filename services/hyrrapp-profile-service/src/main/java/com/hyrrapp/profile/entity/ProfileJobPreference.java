package com.hyrrapp.profile.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_job_preferences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileJobPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "job_category", nullable = false, length = 100)
    @Builder.Default
    private String jobCategory = "Engineering";

    @Column(name = "desired_job_titles", columnDefinition = "TEXT")
    private String desiredJobTitles;

    @Column(name = "work_modes", columnDefinition = "TEXT")
    private String workModes;

    @Column(name = "preferred_locations", columnDefinition = "TEXT")
    private String preferredLocations;

    @Column(name = "employment_types", columnDefinition = "TEXT")
    private String employmentTypes;

    @Column(name = "salary_min", precision = 15, scale = 2)
    private BigDecimal salaryMin;

    @Column(name = "salary_max", precision = 15, scale = 2)
    private BigDecimal salaryMax;

    @Column(name = "salary_currency", length = 10)
    @Builder.Default
    private String salaryCurrency = "INR";

    @Column(name = "prefer_not_to_specify_salary", nullable = false)
    @Builder.Default
    private Boolean preferNotToSpecifySalary = false;

    @Column(name = "notice_period", length = 50)
    private String noticePeriod;

    @Column(name = "expected_salary", length = 50)
    private String expectedSalary;

    @Column(name = "start_date", length = 50)
    private String startDate;

    @Column(name = "visibility", length = 50)
    @Builder.Default
    private String visibility = "everyone";

    @Column(name = "career_objective", length = 500)
    private String careerObjective;

    @Column(name = "target_industry", length = 100)
    private String targetIndustry;

    @Column(name = "preferred_seniority", length = 50)
    private String preferredSeniority;

    @Column(name = "willing_to_relocate", nullable = false)
    @Builder.Default
    private Boolean willingToRelocate = false;

    @Column(name = "work_authorization", length = 100)
    private String workAuthorization;

    @Column(name = "compensation_period", length = 20)
    @Builder.Default
    private String compensationPeriod = "ANNUAL";

    @Column(name = "recruiter_availability", length = 50)
    @Builder.Default
    private String recruiterAvailability = "OPEN";

    @Column(name = "preferred_contact_method", length = 50)
    @Builder.Default
    private String preferredContactMethod = "EMAIL";

    @Column(name = "available_time_window", length = 100)
    private String availableTimeWindow;

    @Column(name = "time_zone", length = 50)
    @Builder.Default
    private String timeZone = "Asia/Kolkata";

    @Column(name = "contact_phone", length = 50)
    private String contactPhone;

    @Column(name = "availability_notes", length = 500)
    private String availabilityNotes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.preferNotToSpecifySalary == null) {
            this.preferNotToSpecifySalary = false;
        }
        if (this.willingToRelocate == null) {
            this.willingToRelocate = false;
        }
        if (this.visibility == null) {
            this.visibility = "everyone";
        }
        if (this.recruiterAvailability == null) {
            this.recruiterAvailability = "OPEN";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
