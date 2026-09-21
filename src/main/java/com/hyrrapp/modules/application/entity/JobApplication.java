package com.hyrrapp.modules.application.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "job_applications",
        indexes = {
                @Index(name = "idx_job_applications_user_id", columnList = "user_id"),
                @Index(name = "idx_job_applications_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_job_applications_user_status", columnList = "user_id, status"),
                @Index(name = "idx_job_applications_created_at", columnList = "created_at"),
                @Index(name = "idx_job_applications_company", columnList = "company_name")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "user_id", nullable = true)
    private User user;

    @Column(name = "company_name", nullable = true, length = 100)
    private String companyName;

    @Column(name = "job_title", nullable = true, length = 100)
    private String jobTitle;

    @Column(name = "job_url", length = 500)
    private String jobUrl;

    @Column(name = "location", length = 100)
    private String location;

    @Convert(converter = EmploymentTypeConverter.class)
    @Column(name = "employment_type", length = 30)
    private EmploymentType employmentType;

    @Column(name = "salary", precision = 15, scale = 2)
    private BigDecimal salary;

    @Column(name = "applied_date", nullable = true)
    private LocalDate appliedDate;

    @Convert(converter = ApplicationStatusConverter.class)
    @Column(name = "status", nullable = true, length = 30)
    @Builder.Default
    private ApplicationStatus status = ApplicationStatus.APPLIED;

    @Column(name = "notes", length = 2000)
    private String notes;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "application", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private java.util.List<ApplicationStatusHistory> statusHistory = new java.util.ArrayList<>();

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "application", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private java.util.List<com.hyrrapp.modules.interview.entity.Interview> interviews = new java.util.ArrayList<>();

    @Column(name = "created_at", nullable = true, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = true)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = ApplicationStatus.APPLIED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
