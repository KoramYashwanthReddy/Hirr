package com.hyrrapp.modules.recruitment.entity;

import com.hyrrapp.modules.recruitment.enums.CommunicationCategory;
import com.hyrrapp.modules.recruitment.enums.CommunicationChannel;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "recruitment_communication_templates",
        indexes = {
                @Index(name = "idx_rct_company_id", columnList = "company_id"),
                @Index(name = "idx_rct_category", columnList = "category"),
                @Index(name = "idx_rct_template_key", columnList = "template_key"),
                @Index(name = "idx_rct_active", columnList = "is_active")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentCommunicationTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "template_key", nullable = false, length = 100)
    private String templateKey;

    @Column(name = "template_name", nullable = false, length = 200)
    private String templateName;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 60)
    private CommunicationCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 30)
    @Builder.Default
    private CommunicationChannel channel = CommunicationChannel.BOTH;

    @Column(name = "subject_template", nullable = false, length = 255)
    private String subjectTemplate;

    @Column(name = "body_template", nullable = false, columnDefinition = "TEXT")
    private String bodyTemplate;

    @Column(name = "supported_variables", length = 500)
    private String supportedVariables;

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "is_system_default", nullable = false)
    @Builder.Default
    private Boolean isSystemDefault = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.channel == null) this.channel = CommunicationChannel.BOTH;
        if (this.version == null) this.version = 1;
        if (this.isActive == null) this.isActive = true;
        if (this.isSystemDefault == null) this.isSystemDefault = false;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

