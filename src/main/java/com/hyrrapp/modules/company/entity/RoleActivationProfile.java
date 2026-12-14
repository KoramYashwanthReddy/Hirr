package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.superadmin.entity.Company;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoleActivationProfile {

    private Long id;

    private User user;

    private Company company;

    private CompanyInvitation invitation;

    private CompanyRole targetRole;

    @Builder.Default
    private ActivationStatus status = ActivationStatus.IN_PROGRESS;

    @Builder.Default
    private Integer currentStep = 1;

    @Builder.Default
    private Integer completionPercentage = 25;

    private String roleData;

    @Builder.Default
    private Boolean verified = false;

    private LocalDateTime verifiedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private LocalDateTime resumeEmailSentAt;

    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = ActivationStatus.IN_PROGRESS;
        }
        if (this.currentStep == null) {
            this.currentStep = 1;
        }
        if (this.completionPercentage == null) {
            this.completionPercentage = 25;
        }
        if (this.verified == null) {
            this.verified = false;
        }
    }

    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
