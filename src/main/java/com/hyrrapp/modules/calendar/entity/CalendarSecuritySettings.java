package com.hyrrapp.modules.calendar.entity;

import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "calendar_security_settings",
        indexes = {
                @Index(name = "idx_cal_sec_settings_company", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalendarSecuritySettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", unique = true)
    private Company company;

    @Column(name = "data_retention_days", nullable = false)
    @Builder.Default
    private Integer dataRetentionDays = 365;

    @Column(name = "anonymize_candidate_after_days", nullable = false)
    @Builder.Default
    private Integer anonymizeCandidateAfterDays = 180;

    @Column(name = "enforce_private_masking", nullable = false)
    @Builder.Default
    private Boolean enforcePrivateMasking = true;

    @Column(name = "restrict_external_sync_providers", nullable = false)
    @Builder.Default
    private Boolean restrictExternalSyncProviders = false;

    @Column(name = "allowed_meeting_providers", nullable = false, length = 255)
    @Builder.Default
    private String allowedMeetingProviders = "GOOGLE_MEET,MICROSOFT_TEAMS,ZOOM";

    @Column(name = "require_webhook_signature_verification", nullable = false)
    @Builder.Default
    private Boolean requireWebhookSignatureVerification = true;

    @Column(name = "audit_log_retention_days", nullable = false)
    @Builder.Default
    private Integer auditLogRetentionDays = 365;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "updated_by", length = 150)
    private String updatedBy;

    @PrePersist
    @PreUpdate
    protected void onPersist() {
        this.updatedAt = LocalDateTime.now();
        if (this.dataRetentionDays == null) this.dataRetentionDays = 365;
        if (this.anonymizeCandidateAfterDays == null) this.anonymizeCandidateAfterDays = 180;
        if (this.enforcePrivateMasking == null) this.enforcePrivateMasking = true;
        if (this.restrictExternalSyncProviders == null) this.restrictExternalSyncProviders = false;
        if (this.allowedMeetingProviders == null) this.allowedMeetingProviders = "GOOGLE_MEET,MICROSOFT_TEAMS,ZOOM";
        if (this.requireWebhookSignatureVerification == null) this.requireWebhookSignatureVerification = true;
        if (this.auditLogRetentionDays == null) this.auditLogRetentionDays = 365;
    }
}
