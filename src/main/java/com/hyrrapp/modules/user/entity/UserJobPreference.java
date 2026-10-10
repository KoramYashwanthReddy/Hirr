package com.hyrrapp.modules.user.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "user_job_preferences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserJobPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    @Column(name = "job_category", nullable = false, length = 100)
    private String jobCategory;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_preferred_job_titles", joinColumns = @JoinColumn(name = "job_preference_id"))
    @Column(name = "job_title", nullable = false, length = 100)
    @Builder.Default
    private Set<String> desiredJobTitles = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_preferred_work_modes", joinColumns = @JoinColumn(name = "job_preference_id"))
    @Column(name = "work_mode", nullable = false, length = 50)
    @Builder.Default
    private Set<String> workModes = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_preferred_locations", joinColumns = @JoinColumn(name = "job_preference_id"))
    @Column(name = "location", nullable = false, length = 100)
    @Builder.Default
    private Set<String> preferredLocations = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_preferred_employment_types", joinColumns = @JoinColumn(name = "job_preference_id"))
    @Column(name = "employment_type", nullable = false, length = 50)
    @Builder.Default
    private Set<String> employmentTypes = new HashSet<>();

    @Column(name = "salary_min", precision = 15, scale = 2)
    private BigDecimal salaryMin;

    @Column(name = "salary_max", precision = 15, scale = 2)
    private BigDecimal salaryMax;

    @Column(name = "salary_currency", length = 10)
    private String salaryCurrency;

    @Column(name = "prefer_not_to_specify_salary", nullable = false)
    @Builder.Default
    private boolean preferNotToSpecifySalary = false;

    @Column(name = "notice_period", length = 50)
    private String noticePeriod;

    @Column(name = "expected_salary", length = 50)
    private String expectedSalary;

    @Column(name = "start_date", length = 50)
    private String startDate;

    @Column(name = "visibility", length = 50)
    @Builder.Default
    private String visibility = "everyone";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
