package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "company_onboardings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyOnboarding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false, unique = true)
    private Company company;

    @Column(name = "profile_completed", nullable = false)
    @Builder.Default
    private boolean profileCompleted = true;

    @Column(name = "verification_completed", nullable = false)
    @Builder.Default
    private boolean verificationCompleted = false;

    @Column(name = "team_invited", nullable = false)
    @Builder.Default
    private boolean teamInvited = false;

    @Column(name = "first_job_created", nullable = false)
    @Builder.Default
    private boolean firstJobCreated = false;

    @Column(name = "workflow_configured", nullable = false)
    @Builder.Default
    private boolean workflowConfigured = false;

    @Column(name = "notifications_configured", nullable = false)
    @Builder.Default
    private boolean notificationsConfigured = false;

    @Column(name = "progress_percentage", nullable = false)
    @Builder.Default
    private int progressPercentage = 35;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        recalculateProgress();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        recalculateProgress();
    }

    public void recalculateProgress() {
        int count = 0;
        if (profileCompleted) count++;
        if (verificationCompleted) count++;
        if (teamInvited) count++;
        if (firstJobCreated) count++;
        if (workflowConfigured) count++;
        if (notificationsConfigured) count++;

        this.progressPercentage = (int) Math.round((count / 6.0) * 100);
    }
}
