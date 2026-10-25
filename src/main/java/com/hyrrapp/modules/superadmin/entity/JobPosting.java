package com.hyrrapp.modules.superadmin.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicUpdate;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@DynamicUpdate
@Table(name = "job_postings")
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

    @Column(nullable = false)
    private String title;

    private String subtitle;

    @Column(nullable = false)
    private String company;

    private String companyDomain;

    private String location;

    private String employmentType;

    private String department;

    private String experienceLevel;

    private String applicationDeadline;

    private String notificationEmail;

    @Builder.Default
    private Boolean requireResume = true;

    @Builder.Default
    private Boolean autoReply = true;

    @Builder.Default
    private String status = "ACTIVE";

    @Builder.Default
    private Integer applicationsCount = 0;

    @Column(length = 2000)
    private String description;

    private String salaryRange;

    @Column(length = 2000)
    private String responsibilities;

    private String postedBy;

    @Builder.Default
    private Integer openingsCount = 2;

    private String contactEmail;

    @Column(length = 1000)
    private String skills;

    @Builder.Default
    private Integer viewsCount = 0;

    @Builder.Default
    private Integer savedCount = 0;

    @Column(name = "dynamic_form_id")
    private Long dynamicFormId;

    @Column(name = "form_version")
    private Integer formVersion;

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
