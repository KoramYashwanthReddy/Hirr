package com.hyrrapp.notification.tenantconfig.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Module 45: Tenant Notification Configuration Entity.
 * Represents tenant-specific overrides for permitted notification settings.
 * Uses optimistic locking via @Version to prevent concurrent update anomalies.
 */
@Entity
@Table(
        name = "notification_tenant_configurations",
        uniqueConstraints = @UniqueConstraint(name = "uk_notif_tenant_cfg", columnNames = {"tenant_id"}),
        indexes = @Index(name = "idx_notif_tenant_cfg_tenant", columnList = "tenant_id")
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationTenantConfigurationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false, unique = true)
    private Long tenantId;

    @Version
    @Column(name = "revision", nullable = false)
    @Builder.Default
    private Long revision = 1L;

    @Column(name = "schema_version", nullable = false, length = 20)
    @Builder.Default
    private String schemaVersion = "1.0";

    @Column(name = "default_locale", length = 10)
    private String defaultLocale;

    @Column(name = "reminder_lead_time_minutes")
    private Integer reminderLeadTimeMinutes;

    @Column(name = "sender_display_name", length = 100)
    private String senderDisplayName;

    @Column(name = "reply_to_email", length = 255)
    private String replyToEmail;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    @Column(name = "primary_brand_color_hex", length = 10)
    private String primaryBrandColorHex;

    @Column(name = "email_channel_enabled")
    private Boolean emailChannelEnabled;

    @Column(name = "in_app_channel_enabled")
    private Boolean inAppChannelEnabled;

    @Column(name = "sms_channel_enabled")
    private Boolean smsChannelEnabled;

    @Column(name = "webhook_channel_enabled")
    private Boolean webhookChannelEnabled;

    @Column(name = "quiet_hours_enabled")
    private Boolean quietHoursEnabled;

    @Column(name = "quiet_hours_start", length = 10)
    private String quietHoursStart;

    @Column(name = "quiet_hours_end", length = 10)
    private String quietHoursEnd;

    @Column(name = "timezone", length = 60)
    private String timezone;

    @Column(name = "digest_frequency", length = 20)
    private String digestFrequency;

    @Column(name = "permitted_categories", length = 500)
    private String permittedCategories;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "change_reason", length = 500)
    private String changeReason;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (schemaVersion == null) schemaVersion = "1.0";
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

