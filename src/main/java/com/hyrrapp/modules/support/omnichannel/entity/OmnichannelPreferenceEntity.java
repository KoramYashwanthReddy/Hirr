package com.hyrrapp.modules.support.omnichannel.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_omnichannel_preferences")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelPreferenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "preference_id", nullable = false, unique = true, length = 64)
    private String preferenceId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_email", nullable = false, length = 256)
    private String userEmail;

    @Column(name = "company_id", nullable = false, length = 128)
    @Builder.Default
    private String companyId = "GLOBAL";

    @Column(name = "in_app_enabled", nullable = false)
    @Builder.Default
    private boolean inAppEnabled = true;

    @Column(name = "email_enabled", nullable = false)
    @Builder.Default
    private boolean emailEnabled = true;

    @Column(name = "live_chat_enabled", nullable = false)
    @Builder.Default
    private boolean liveChatEnabled = true;

    @Column(name = "sms_enabled", nullable = false)
    @Builder.Default
    private boolean smsEnabled = false;

    @Column(name = "whatsapp_enabled", nullable = false)
    @Builder.Default
    private boolean whatsappEnabled = false;

    @Column(name = "promotional_opt_in", nullable = false)
    @Builder.Default
    private boolean promotionalOptIn = false;

    @Column(name = "preferred_channel", nullable = false, length = 64)
    @Builder.Default
    private String preferredChannel = "IN_APP";

    @Column(name = "consent_evidence_ref", nullable = false, length = 128)
    @Builder.Default
    private String consentEvidenceRef = "ACCOUNT_TERMS_SERVICE_CONSENT";

    @Column(name = "consent_updated_at", nullable = false)
    private Instant consentUpdatedAt;

    @Column(name = "updated_by", nullable = false, length = 128)
    @Builder.Default
    private String updatedBy = "SYSTEM";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
        if (this.consentUpdatedAt == null) this.consentUpdatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}

