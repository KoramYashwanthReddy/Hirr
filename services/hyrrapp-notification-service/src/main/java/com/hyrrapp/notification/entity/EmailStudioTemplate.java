package com.hyrrapp.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "email_studio_templates",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_email_studio_tpl_key_locale", columnNames = {"template_key", "locale"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailStudioTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "template_key", nullable = false, length = 100)
    private String templateKey;

    @Column(name = "locale", nullable = false, length = 20)
    @Builder.Default
    private String locale = "en";

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "family", nullable = false, length = 60)
    private String family;

    @Column(name = "default_purpose", nullable = false, length = 60)
    private String defaultPurpose;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private EmailTemplateStudioStatus status = EmailTemplateStudioStatus.PUBLISHED;

    @Column(name = "active_version_number")
    private Integer activeVersionNumber;

    @Column(name = "latest_version_number", nullable = false)
    @Builder.Default
    private Integer latestVersionNumber = 1;

    @Column(name = "draft_version_number")
    private Integer draftVersionNumber;

    @Column(name = "subject_template", nullable = false, length = 300)
    private String subjectTemplate;

    @Column(name = "title_template", nullable = false, length = 300)
    private String titleTemplate;

    @Column(name = "preheader_template", length = 300)
    private String preheaderTemplate;

    @Column(name = "body_message_template", nullable = false, columnDefinition = "TEXT")
    private String bodyMessageTemplate;

    @Column(name = "status_badge_label", length = 100)
    private String statusBadgeLabel;

    @Column(name = "status_badge_tone", length = 30)
    private String statusBadgeTone;

    @Column(name = "primary_cta_label", length = 120)
    private String primaryCtaLabel;

    @Column(name = "primary_cta_url", length = 500)
    private String primaryCtaUrl;

    @Column(name = "secondary_link_label", length = 120)
    private String secondaryLinkLabel;

    @Column(name = "secondary_link_url", length = 500)
    private String secondaryLinkUrl;

    @Column(name = "security_callout", length = 1000)
    private String securityCallout;

    @Column(name = "required_variables_csv", nullable = false, length = 500)
    @Builder.Default
    private String requiredVariablesCsv = "title,message";

    @Column(name = "optional_variables_csv", length = 500)
    private String optionalVariablesCsv;

    @Column(name = "created_by", length = 120)
    private String createdBy;

    @Column(name = "updated_by", length = 120)
    private String updatedBy;

    @Column(name = "published_by", length = 120)
    private String publishedBy;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "lock_version", nullable = false)
    @Builder.Default
    private Long lockVersion = 0L;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = this.createdAt;
        }
        if (this.locale == null || this.locale.isBlank()) {
            this.locale = "en";
        }
        if (this.status == null) {
            this.status = EmailTemplateStudioStatus.PUBLISHED;
        }
        if (this.latestVersionNumber == null) {
            this.latestVersionNumber = 1;
        }
        if (this.lockVersion == null) {
            this.lockVersion = 0L;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

