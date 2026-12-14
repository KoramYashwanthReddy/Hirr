package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(
        name = "company_members",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_company_members_user_company", columnNames = {"user_id", "company_id"})
        },
        indexes = {
                @Index(name = "idx_company_members_company_id", columnList = "company_id"),
                @Index(name = "idx_company_members_user_id", columnList = "user_id"),
                @Index(name = "idx_company_members_role", columnList = "role")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "activation_data", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, Object> activationData = new HashMap<>();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "user_id", insertable = false, updatable = false)
    private Long userId;

    public Long getUserId() {
        if (this.userId != null) return this.userId;
        return this.user != null ? this.user.getId() : null;
    }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "company_id", insertable = false, updatable = false)
    private Long companyId;

    public Long getCompanyId() {
        if (this.companyId != null) return this.companyId;
        return this.company != null ? this.company.getId() : null;
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 30)
    private CompanyRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private CompanyMemberStatus status = CompanyMemberStatus.ACTIVE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invited_by_user_id")
    private User invitedBy;

    @Column(name = "invited_by_user_id", insertable = false, updatable = false)
    private Long invitedByUserId;

    public Long getInvitedByUserId() {
        if (this.invitedByUserId != null) return this.invitedByUserId;
        return this.invitedBy != null ? this.invitedBy.getId() : null;
    }

    @Column(name = "department", length = 100)
    private String department;

    @Column(name = "department_id")
    private Long departmentId;

    @Column(name = "title", length = 100)
    private String title;

    @Column(name = "work_email", length = 150)
    private String workEmail;

    @Column(name = "employment_type", length = 50)
    private String employmentType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reports_to_member_id")
    private CompanyMember reportsTo;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "location", length = 100)
    private String location;

    @Column(name = "time_zone", length = 50)
    private String timeZone;

    @Column(name = "about", columnDefinition = "TEXT")
    private String about;

    @Column(name = "access_type", length = 30)
    @Builder.Default
    private String accessType = "FULL";

    @Column(name = "permissions", columnDefinition = "TEXT")
    private String permissions;

    @Column(name = "linkedin_url")
    private String linkedinUrl;

    @Column(name = "twitter_url")
    private String twitterUrl;

    @Column(name = "github_url")
    private String githubUrl;

    @Column(name = "website_url")
    private String websiteUrl;

    @Column(name = "experience")
    private String experience;

    @Column(name = "skills", columnDefinition = "TEXT")
    private String skills;

    @Column(name = "emergency_contact_name")
    private String emergencyContactName;

    @Column(name = "emergency_contact_phone")
    private String emergencyContactPhone;

    @Column(name = "emergency_contact_relation")
    private String emergencyContactRelation;

    @Column(name = "last_active")
    private LocalDateTime lastActive;

    @Column(name = "joined_at")
    private LocalDateTime joinedAt;

    @Column(name = "removed_at")
    private LocalDateTime removedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "removed_by_user_id")
    private User removedBy;

    @Column(name = "removed_by_user_id", insertable = false, updatable = false)
    private Long removedByUserId;

    public Long getRemovedByUserId() {
        if (this.removedByUserId != null) return this.removedByUserId;
        return this.removedBy != null ? this.removedBy.getId() : null;
    }

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.joinedAt == null && this.status == CompanyMemberStatus.ACTIVE) {
            this.joinedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
