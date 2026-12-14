package com.hyrrapp.modules.hiringmanager.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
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

    @JsonIgnore
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "approval_chain", nullable = false, columnDefinition = "jsonb default '{}'::jsonb")
    @Builder.Default
    private JsonNode approvalChain = JsonNodeFactory.instance.objectNode();

    @JsonIgnore
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "workflow_template", nullable = false, columnDefinition = "jsonb default '{}'::jsonb")
    @Builder.Default
    private JsonNode workflowTemplate = JsonNodeFactory.instance.objectNode();

    @PrePersist
    protected void initializeJobConfiguration() {
        if (approvalChain == null) approvalChain = JsonNodeFactory.instance.objectNode();
        if (workflowTemplate == null) workflowTemplate = JsonNodeFactory.instance.objectNode();
    }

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

    @Column(name = "headcount_approved")
    @Builder.Default
    private Integer headcountApproved = 1;

    @Column(name = "headcount_filled", nullable = false)
    @Builder.Default
    private Integer headcountFilled = 0;

    @Column(name = "allocated_budget", precision = 15, scale = 2)
    private BigDecimal allocatedBudget;

    @Column(name = "currency", length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "min_salary", precision = 15, scale = 2)
    private BigDecimal minSalary;

    @Column(name = "max_salary", precision = 15, scale = 2)
    private BigDecimal maxSalary;

    @Column(name = "min_experience_years")
    private Integer minExperienceYears;

    @Column(name = "max_experience_years")
    private Integer maxExperienceYears;

    @Column(name = "education_requirements", columnDefinition = "TEXT")
    private String educationRequirements;

    @Column(name = "team", length = 100)
    private String team;

    @Column(name = "current_approval_stage")
    @Builder.Default
    private Integer currentApprovalStage = 0;

    @Column(name = "total_approval_stages")
    @Builder.Default
    private Integer totalApprovalStages = 0;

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
