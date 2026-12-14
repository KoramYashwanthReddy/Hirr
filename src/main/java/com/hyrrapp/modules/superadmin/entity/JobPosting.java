package com.hyrrapp.modules.superadmin.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import jakarta.persistence.*;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

@Entity
@DynamicUpdate
@Table(
        name = "job_postings",
        indexes = {
                @Index(name = "idx_job_postings_company_id", columnList = "company_id"),
                @Index(name = "idx_job_postings_user_id", columnList = "user_id"),
                @Index(name = "idx_job_postings_status", columnList = "status"),
                @Index(name = "idx_job_postings_location", columnList = "location"),
                @Index(name = "idx_job_postings_created_at", columnList = "created_at"),
                @Index(name = "idx_job_postings_published_at", columnList = "published_at"),
                @Index(name = "idx_job_postings_expires_at", columnList = "expires_at"),
                @Index(name = "idx_job_postings_status_published", columnList = "status, published_at"),
                @Index(name = "idx_job_postings_company_status", columnList = "company_id, status"),
                @Index(name = "idx_job_postings_user_status", columnList = "user_id, status"),
                @Index(name = "idx_job_postings_scheduled", columnList = "status, scheduled_publish_at"),
                @Index(name = "idx_job_postings_approval_status", columnList = "approval_status"),
                @Index(name = "idx_job_postings_assigned_recruiter", columnList = "assigned_recruiter_id"),
                @Index(name = "idx_job_postings_assigned_hm", columnList = "assigned_hiring_manager_id"),
                @Index(name = "idx_job_postings_comp_id_status", columnList = "company_id, id, status"),
                @Index(name = "idx_job_postings_user_id_status", columnList = "user_id, id, status"),
                @Index(name = "idx_job_postings_tenant_recruiter", columnList = "company_id, assigned_recruiter_id, status"),
                @Index(name = "idx_job_postings_comp_published", columnList = "company_id, status, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobPosting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "workspace_id")
    private Long workspaceId;

    @JsonIgnore
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "form_schema", nullable = false, columnDefinition = "jsonb default '{}'::jsonb")
    @Builder.Default
    private JsonNode formSchema = JsonNodeFactory.instance.objectNode();

    @JsonIgnore
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "screening_config", nullable = false, columnDefinition = "jsonb default '{}'::jsonb")
    @Builder.Default
    private JsonNode screeningConfig = JsonNodeFactory.instance.objectNode();

    @JsonIgnore
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "distribution_config", nullable = false, columnDefinition = "jsonb default '{}'::jsonb")
    @Builder.Default
    private JsonNode distributionConfig = JsonNodeFactory.instance.objectNode();

    @JsonIgnore
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", nullable = false, columnDefinition = "jsonb default '{}'::jsonb")
    @Builder.Default
    private JsonNode metadata = JsonNodeFactory.instance.objectNode();

    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false)
    private String title;

    private String subtitle;

    @Column(name = "company")
    private String company;

    private String companyDomain;

    private String location;

    @Column(name = "location_id")
    private Long locationId;

    private String employmentType;

    private String department;

    @Column(name = "category_id")
    private Long categoryId;

    private String experienceLevel;

    @Convert(converter = JobApplicationDeadlineConverter.class)
    @Column(name = "application_deadline", columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private String applicationDeadline;

    private String notificationEmail;

    @Builder.Default
    private Boolean requireResume = true;

    @Builder.Default
    private Boolean autoReply = true;

    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "is_public", nullable = false, columnDefinition = "boolean default true")
    @Builder.Default
    private Boolean isPublic = true;

    @Builder.Default
    private Integer applicationsCount = 0;

    @Column(length = 2000)
    private String description;

    private String salaryRange;

    @Column(name = "salary_min", precision = 15, scale = 2)
    private BigDecimal salaryMin;

    @Column(name = "salary_max", precision = 15, scale = 2)
    private BigDecimal salaryMax;

    @Column(name = "currency", length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "pay_period", length = 30)
    @Builder.Default
    private String payPeriod = "ANNUAL";

    @Column(name = "compensation_type", length = 30)
    @Builder.Default
    private String compensationType = "RANGE";

    @Column(name = "is_salary_negotiable")
    @Builder.Default
    private Boolean isSalaryNegotiable = false;

    @Column(name = "is_salary_disclosed")
    @Builder.Default
    private Boolean isSalaryDisclosed = true;

    @Column(name = "work_mode", length = 50)
    @Builder.Default
    private String workMode = "On-site";

    @Column(name = "workplace_type", length = 50)
    private String workplaceType;

    @Column(length = 2000)
    private String responsibilities;

    private String postedBy;

    @Builder.Default
    private Integer openingsCount = 2;

    private String contactEmail;

    @Column(length = 1000)
    private String skills;

    @Column(name = "required_skills", length = 2000)
    private String requiredSkills;

    @Column(name = "preferred_skills", length = 2000)
    private String preferredSkills;

    @Column(name = "required_qualifications", length = 3000)
    private String requiredQualifications;

    @Column(name = "preferred_qualifications", length = 3000)
    private String preferredQualifications;

    @Column(name = "min_experience_years")
    private Integer minExperienceYears;

    @Column(name = "max_experience_years")
    private Integer maxExperienceYears;

    @Column(name = "education_requirement", length = 150)
    private String educationRequirement;

    @Column(name = "certifications_requirement", length = 500)
    private String certificationsRequirement;

    @Column(name = "benefits", length = 2000)
    private String benefits;

    @Column(name = "custom_fields", columnDefinition = "TEXT")
    private String customFields;

    @Column(name = "has_screening_questions")
    @Builder.Default
    private Boolean hasScreeningQuestions = false;

    @Builder.Default
    private Integer viewsCount = 0;

    @Builder.Default
    private Integer savedCount = 0;

    public Integer getStarCount() {
        return this.savedCount != null ? this.savedCount : 0;
    }

    public Long getTotalStars() {
        return this.savedCount != null ? this.savedCount.longValue() : 0L;
    }

    @Column(name = "dynamic_form_id")
    private Long dynamicFormId;

    @Column(name = "form_version")
    private Integer formVersion;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "scheduled_publish_at")
    private LocalDateTime scheduledPublishAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "close_reason")
    private String closeReason;

    @Column(name = "paused_at")
    private LocalDateTime pausedAt;

    @Column(name = "approval_status")
    @Builder.Default
    private String approvalStatus = "APPROVED";

    @Column(name = "approval_notes", length = 1000)
    private String approvalNotes;

    @Column(name = "approved_by")
    private String approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "assigned_recruiter_id")
    private Long assignedRecruiterId;

    @Column(name = "assigned_recruiter_name")
    private String assignedRecruiterName;

    @Column(name = "assigned_hiring_manager_id")
    private Long assignedHiringManagerId;

    @Column(name = "assigned_hiring_manager_name")
    private String assignedHiringManagerName;

    @Column(name = "is_featured", nullable = false)
    @Builder.Default
    private Boolean isFeatured = false;

    @Column(name = "promotion_tier", length = 50)
    private String promotionTier;

    @Column(name = "promotion_expires_at")
    private LocalDateTime promotionExpiresAt;

    @Column(name = "featured_credit_redemption_ref", length = 64)
    private String featuredCreditRedemptionRef;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Transient
    private String companyLogoUrl;

    @Transient
    private String companyWebsite;

    @Transient
    private String companyIndustry;

    @Transient
    private String companySize;

    @Transient
    private String companyDescription;

    @Transient
    private Boolean isCompanyVerified;

    @Transient
    private Boolean hasApplied;

    @Transient
    private String applicationStatus;

    @Transient
    private Boolean canApply;

    @Transient
    private Boolean isStarred;

    @Column(name = "external_apply_url", length = 1000)
    private String externalApplyUrl;

    public String getWorkplaceType() {
        if (this.workMode != null && !this.workMode.isBlank()) {
            if ("remote".equalsIgnoreCase(this.workMode)) return "Remote";
            if ("hybrid".equalsIgnoreCase(this.workMode)) return "Hybrid";
            if ("on-site".equalsIgnoreCase(this.workMode) || "onsite".equalsIgnoreCase(this.workMode)) {
                String combined = ((this.location != null ? this.location : "") + " " + (this.title != null ? this.title : "")).toLowerCase();
                if (combined.contains("remote")) return "Remote";
                if (combined.contains("hybrid")) return "Hybrid";
                return "On-site";
            }
            return this.workMode;
        }
        String combined = ((this.location != null ? this.location : "") + " " + (this.title != null ? this.title : "")).toLowerCase();
        if (combined.contains("remote")) return "Remote";
        if (combined.contains("hybrid")) return "Hybrid";
        return "On-site";
    }

    @PrePersist
    protected void onCreate() {
        if (this.formSchema == null) this.formSchema = JsonNodeFactory.instance.objectNode();
        if (this.screeningConfig == null) this.screeningConfig = JsonNodeFactory.instance.objectNode();
        if (this.distributionConfig == null) this.distributionConfig = JsonNodeFactory.instance.objectNode();
        if (this.metadata == null) this.metadata = JsonNodeFactory.instance.objectNode();
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = LocalDateTime.now();
        }
        if (this.isFeatured == null) {
            this.isFeatured = false;
        }
        if (this.isSalaryDisclosed == null) {
            this.isSalaryDisclosed = true;
        }
        if (this.currency == null || this.currency.isBlank()) {
            this.currency = "INR";
        }
        if (this.payPeriod == null || this.payPeriod.isBlank()) {
            this.payPeriod = "ANNUAL";
        }
        if (this.compensationType == null || this.compensationType.isBlank()) {
            this.compensationType = "RANGE";
        }
        if (this.isSalaryNegotiable == null) {
            this.isSalaryNegotiable = false;
        }
        if (this.workMode == null || this.workMode.isBlank()) {
            this.workMode = "On-site";
        }
        if (this.hasScreeningQuestions == null) {
            this.hasScreeningQuestions = this.dynamicFormId != null;
        }
        this.isPublic = hasPublicLifecycleState() && this.archivedAt == null;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        this.isPublic = hasPublicLifecycleState() && this.archivedAt == null;
    }

    public boolean isPubliclyDiscoverable() {
        return Boolean.TRUE.equals(this.isPublic)
                && this.archivedAt == null
                && hasPublicLifecycleState();
    }

    private boolean hasPublicLifecycleState() {
        if (!("ACTIVE".equalsIgnoreCase(this.status) || "PUBLISHED".equalsIgnoreCase(this.status))) {
            return false;
        }
        if (this.approvalStatus != null && !"APPROVED".equalsIgnoreCase(this.approvalStatus)) {
            return false;
        }
        if (this.scheduledPublishAt != null && this.scheduledPublishAt.isAfter(LocalDateTime.now())) {
            return false;
        }
        if (this.expiresAt != null && !this.expiresAt.isAfter(LocalDateTime.now())) {
            return false;
        }
        return true;
    }

    public boolean hasActivePromotion() {
        return Boolean.TRUE.equals(this.isFeatured)
                && (this.promotionExpiresAt == null || this.promotionExpiresAt.isAfter(LocalDateTime.now()));
    }

    public String getFormattedSalary(boolean isViewerAuthorized) {
        if (Boolean.FALSE.equals(this.isSalaryDisclosed) && !isViewerAuthorized) {
            return "Competitive";
        }
        if (this.salaryMin != null && this.salaryMax != null) {
            String curr = this.currency != null ? this.currency : "INR";
            String period = this.payPeriod != null ? " / " + this.payPeriod.toLowerCase() : "";
            if (this.salaryMin.compareTo(this.salaryMax) == 0) {
                return String.format("%s %,.0f%s", curr, this.salaryMin.doubleValue(), period);
            }
            return String.format("%s %,.0f - %,.0f%s", curr, this.salaryMin.doubleValue(), this.salaryMax.doubleValue(), period);
        } else if (this.salaryMin != null) {
            String curr = this.currency != null ? this.currency : "INR";
            return String.format("From %s %,.0f", curr, this.salaryMin.doubleValue());
        } else if (this.salaryRange != null && !this.salaryRange.isBlank()) {
            return this.salaryRange;
        }
        return Boolean.FALSE.equals(this.isSalaryDisclosed) ? "Competitive" : "Not Disclosed";
    }

    public String getFormattedExperienceRange() {
        if (this.minExperienceYears != null && this.maxExperienceYears != null) {
            return this.minExperienceYears + "-" + this.maxExperienceYears + " yrs";
        } else if (this.minExperienceYears != null) {
            return this.minExperienceYears + "+ yrs";
        } else if (this.experienceLevel != null && !this.experienceLevel.isBlank()) {
            return this.experienceLevel;
        }
        return null;
    }
}
