package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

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

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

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
