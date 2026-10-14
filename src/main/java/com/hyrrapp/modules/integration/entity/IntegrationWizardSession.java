package com.hyrrapp.modules.integration.entity;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.model.WizardAuthorizationStatus;
import com.hyrrapp.modules.integration.model.WizardSessionStatus;
import com.hyrrapp.modules.integration.model.WizardStage;
import com.hyrrapp.modules.integration.model.WizardValidationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_wizard_sessions",
        indexes = {
                @Index(name = "idx_integ_wiz_session_id", columnList = "session_id", unique = true),
                @Index(name = "idx_integ_wiz_user", columnList = "user_id"),
                @Index(name = "idx_integ_wiz_company", columnList = "company_id"),
                @Index(name = "idx_integ_wiz_status", columnList = "status"),
                @Index(name = "idx_integ_wiz_expires", columnList = "expires_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationWizardSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, unique = true, length = 64)
    private String sessionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "provider_id", length = 64)
    private String providerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", length = 30)
    private IntegrationScope scope;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_stage", nullable = false, length = 30)
    @Builder.Default
    private WizardStage currentStage = WizardStage.SELECT_PROVIDER;

    /**
     * Safe JSON configuration draft. Sensitive secrets must never be placed here.
     */
    @Column(name = "config_draft", columnDefinition = "TEXT")
    private String configDraft;

    @Enumerated(EnumType.STRING)
    @Column(name = "authorization_status", nullable = false, length = 30)
    @Builder.Default
    private WizardAuthorizationStatus authorizationStatus = WizardAuthorizationStatus.NOT_STARTED;

    @Column(name = "oauth_state", length = 64)
    private String oauthState;

    @Enumerated(EnumType.STRING)
    @Column(name = "validation_status", nullable = false, length = 30)
    @Builder.Default
    private WizardValidationStatus validationStatus = WizardValidationStatus.PENDING;

    @Column(name = "validation_message", length = 500)
    private String validationMessage;

    @Column(name = "completed_instance_id")
    private Long completedInstanceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private WizardSessionStatus status = WizardSessionStatus.ACTIVE;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
        if (this.expiresAt == null) this.expiresAt = now.plusHours(2);
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isExpired() {
        return LocalDateTime.now().isAfter(this.expiresAt) || this.status == WizardSessionStatus.EXPIRED;
    }
}
