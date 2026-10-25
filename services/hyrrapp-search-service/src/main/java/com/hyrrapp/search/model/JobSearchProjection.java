package com.hyrrapp.search.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "search_job_projections")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobSearchProjection {

    @Id
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(name = "company_name", nullable = false)
    private String companyName;

    @Column(name = "company_id")
    private Long companyId;

    private String location;

    @Column(name = "work_mode")
    private String workMode; // REMOTE, HYBRID, ONSITE

    @Column(name = "employment_type")
    private String employmentType; // FULL_TIME, PART_TIME, CONTRACT, INTERNSHIP

    @Column(name = "experience_level")
    private String experienceLevel; // ENTRY_LEVEL, MID_LEVEL, SENIOR_LEVEL, LEAD, EXECUTIVE

    private String department;

    @Column(columnDefinition = "TEXT")
    private String skills;

    @Column(name = "salary_min")
    private Integer salaryMin;

    @Column(name = "salary_max")
    private Integer salaryMax;

    @Builder.Default
    private String currency = "INR";

    @Column(columnDefinition = "TEXT")
    private String description;

    @Builder.Default
    @Column(nullable = false)
    private String status = "ACTIVE";

    @Column(name = "posted_at")
    private LocalDateTime postedAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Builder.Default
    @Column(name = "easy_apply")
    private Boolean easyApply = false;

    @Builder.Default
    @Column(name = "applicant_count")
    private Integer applicantCount = 0;
}
