package com.hyrrapp.modules.hiringmanager.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "job_requisitions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobRequisition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "requisition_number", nullable = false, unique = true, length = 50)
    private String requisitionNumber;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "company_name", length = 255)
    private String companyName;

    @Column(name = "department", length = 100)
    private String department;

    @Column(name = "hiring_manager_id", nullable = false)
    private Long hiringManagerId;

    @Column(name = "hiring_manager_name", length = 100)
    private String hiringManagerName;

    @Column(name = "hiring_manager_email", length = 100)
    private String hiringManagerEmail;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "justification", columnDefinition = "TEXT")
    private String justification;

    @Column(name = "employment_type", length = 50)
    private String employmentType;

    @Column(name = "work_arrangement", length = 50)
    private String workArrangement;

    @Column(name = "location", length = 255)
    private String location;

    @Column(name = "openings_count", nullable = false)
    @Builder.Default
    private Integer openingsCount = 1;

    @Column(name = "experience_level", length = 50)
    private String experienceLevel;

    @Column(name = "salary_range", length = 100)
    private String salaryRange;

    @Column(name = "required_skills", columnDefinition = "TEXT")
    private String requiredSkills;

    @Column(name = "preferred_qualifications", columnDefinition = "TEXT")
    private String preferredQualifications;

    @Column(name = "target_hiring_date")
    private LocalDate targetHiringDate;

    @Column(name = "priority", nullable = false, length = 30)
    @Builder.Default
    private String priority = "MEDIUM";

    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private String status = "DRAFT";

    @Column(name = "approval_policy", length = 50)
    @Builder.Default
    private String approvalPolicy = "STANDARD";

    @Column(name = "job_posting_id")
    private Long jobPostingId;

    @Column(name = "assigned_recruiter_id")
    private Long assignedRecruiterId;

    @Column(name = "assigned_recruiter_name", length = 255)
    private String assignedRecruiterName;

    @Column(name = "reviewer_id")
    private Long reviewerId;

    @Column(name = "reviewer_name", length = 255)
    private String reviewerName;

    @Column(name = "reviewer_notes", columnDefinition = "TEXT")
    private String reviewerNotes;

    @Column(name = "changes_feedback", columnDefinition = "TEXT")
    private String changesFeedback;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "decision_at")
    private LocalDateTime decisionAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
