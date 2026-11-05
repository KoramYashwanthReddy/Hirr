package com.hyrrapp.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "email_studio_template_versions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_email_studio_tpl_ver", columnNames = {"template_id", "version_number"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailStudioTemplateVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "template_id", nullable = false)
    private Long templateId;

    @Column(name = "template_key", nullable = false, length = 100)
    private String templateKey;

    @Column(name = "locale", nullable = false, length = 20)
    private String locale;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private EmailTemplateStudioStatus status;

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
    private String requiredVariablesCsv;

    @Column(name = "optional_variables_csv", length = 500)
    private String optionalVariablesCsv;

    @Column(name = "rendered_html_snapshot", columnDefinition = "TEXT")
    private String renderedHtmlSnapshot;

    @Column(name = "rendered_plain_text_snapshot", columnDefinition = "TEXT")
    private String renderedPlainTextSnapshot;

    @Column(name = "content_sha256", length = 64)
    private String contentSha256;

    @Column(name = "validation_passed", nullable = false)
    @Builder.Default
    private boolean validationPassed = true;

    @Column(name = "validation_summary_json", columnDefinition = "TEXT")
    private String validationSummaryJson;

    @Column(name = "change_reason", length = 500)
    private String changeReason;

    @Column(name = "restored_from_version")
    private Integer restoredFromVersion;

    @Column(name = "actor_id", length = 120)
    private String actorId;

    @Column(name = "actor_role", length = 60)
    private String actorRole;

    @Column(name = "correlation_id", length = 120)
    private String correlationId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}

