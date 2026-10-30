package com.hyrrapp.modules.recruitment.entity;

import com.hyrrapp.modules.recruitment.enums.PreHireRequirementCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "pre_hire_requirement_templates",
        indexes = {
                @Index(name = "idx_phrt_company_id", columnList = "company_id"),
                @Index(name = "idx_phrt_category", columnList = "category"),
                @Index(name = "idx_phrt_req_key", columnList = "requirement_key"),
                @Index(name = "idx_phrt_active", columnList = "is_active")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreHireRequirementTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "requirement_key", nullable = false, length = 100)
    private String requirementKey;

    @Column(name = "requirement_name", nullable = false, length = 200)
    private String requirementName;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 60)
    private PreHireRequirementCategory category;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_mandatory", nullable = false)
    @Builder.Default
    private Boolean isMandatory = true;

    @Column(name = "evidence_required", nullable = false)
    @Builder.Default
    private Boolean evidenceRequired = true;

    @Column(name = "acceptable_document_types", length = 150)
    @Builder.Default
    private String acceptableDocumentTypes = "PDF,PNG,JPEG";

    @Column(name = "display_order")
    @Builder.Default
    private Integer displayOrder = 0;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.isMandatory == null) {
            this.isMandatory = true;
        }
        if (this.evidenceRequired == null) {
            this.evidenceRequired = true;
        }
        if (this.isActive == null) {
            this.isActive = true;
        }
        if (this.displayOrder == null) {
            this.displayOrder = 0;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

