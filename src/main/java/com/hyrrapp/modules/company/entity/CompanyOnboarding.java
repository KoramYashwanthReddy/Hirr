package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.superadmin.entity.Company;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyOnboarding {

    private Long id;

    private Company company;

    @Builder.Default
    private boolean profileCompleted = true;

    @Builder.Default
    private boolean verificationCompleted = false;

    @Builder.Default
    private boolean teamInvited = false;

    @Builder.Default
    private boolean firstJobCreated = false;

    @Builder.Default
    private boolean workflowConfigured = false;

    @Builder.Default
    private boolean notificationsConfigured = false;

    @Builder.Default
    private int progressPercentage = 35;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        recalculateProgress();
    }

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
