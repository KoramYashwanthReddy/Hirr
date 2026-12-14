package com.hyrrapp.modules.superadmin.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.*;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "companies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "onboarding_state", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, Object> onboardingState = new HashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "registration_draft", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, Object> registrationDraft = new HashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @JsonIgnore
    @Column(name = "job_form_templates", nullable = false, columnDefinition = "jsonb default '{}'::jsonb")
    @Builder.Default
    private Map<String, Object> jobFormTemplates = new HashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @JsonIgnore
    @Column(name = "job_requisition_workflow_templates", nullable = false, columnDefinition = "jsonb default '{}'::jsonb")
    @Builder.Default
    private Map<String, Object> jobRequisitionWorkflowTemplates = new HashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @JsonIgnore
    @Column(name = "hiring_templates", nullable = false, columnDefinition = "jsonb default '{}'::jsonb")
    @Builder.Default
    private Map<String, Object> hiringTemplates = new HashMap<>();

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String domain;

    private String website;
    private String logoUrl;
    private String industry;
    private String companySize;
    private String email;
    private String phone;
    private String address;
    private String country;
    private String state;
    private String city;

    @Column(name = "postal_code", length = 50)
    private String postalCode;

    @Column(length = 2000)
    private String description;

    private String contactPersonName;
    private String contactJobTitle;
    private String contactEmail;
    private String contactPhone;

    @Builder.Default
    private Boolean sendDirectMessage = true;

    @Builder.Default
    private String status = "ACTIVE";

    @Builder.Default
    private String verification = "UNVERIFIED";

    @Column(name = "deleted", columnDefinition = "boolean default false")
    @Builder.Default
    private Boolean deleted = false;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(length = 1000)
    private String adminNotes;

    @Builder.Default
    private Integer membersCount = 1;

    @Builder.Default
    private Integer jobsCount = 0;

    private String legalRegisteredName;
    private String businessRegistrationNo;
    private String taxIdEin;
    private Integer foundedYear;
    private String companyType;
    private String socialLinkedin;
    private String socialTwitter;
    private String socialGithub;

    @Column(name = "social_instagram")
    private String socialInstagram;

    @Column(name = "social_youtube")
    private String socialYoutube;

    @Column(name = "social_facebook")
    private String socialFacebook;

    @Column(name = "primary_brand_color", length = 20)
    @Builder.Default
    private String primaryBrandColor = "#2563EB";

    @Column(name = "secondary_brand_color", length = 20)
    @Builder.Default
    private String secondaryBrandColor = "#0F172A";

    @Column(name = "tagline", length = 500)
    private String tagline;

    @Column(name = "banner_url", columnDefinition = "TEXT")
    private String bannerUrl;

    @Builder.Default
    private Integer riskScore = 0;

    @Builder.Default
    private String riskLevel = "LOW";

    @Builder.Default
    private String verificationStatus = "DRAFT";

    private String annualHiringVolume;
    private String primaryHiringRegions;

    @Builder.Default
    private Integer expectedRecruiters = 1;

    @Builder.Default
    private Integer expectedInterviewers = 1;

    private LocalDateTime createdAt;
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
