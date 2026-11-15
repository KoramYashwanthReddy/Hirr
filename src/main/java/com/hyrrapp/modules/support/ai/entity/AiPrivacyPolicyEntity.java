package com.hyrrapp.modules.support.ai.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_ai_privacy_policies",
        indexes = {
                @Index(name = "idx_saipp_op_type", columnList = "operation_type"),
                @Index(name = "idx_saipp_classification", columnList = "data_classification"),
                @Index(name = "idx_saipp_is_active", columnList = "is_active")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiPrivacyPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_code", nullable = false, unique = true, length = 64)
    private String policyCode;

    @Column(name = "operation_type", nullable = false, length = 64)
    private String operationType;

    @Column(name = "data_classification", nullable = false, length = 32)
    private String dataClassification; // PUBLIC, INTERNAL, CONFIDENTIAL, RESTRICTED

    @Column(name = "allow_external_processing", nullable = false)
    @Builder.Default
    private Boolean allowExternalProcessing = false;

    @Column(name = "redaction_required", nullable = false)
    @Builder.Default
    private Boolean redactionRequired = true;

    @Column(name = "redact_emails", nullable = false)
    @Builder.Default
    private Boolean redactEmails = true;

    @Column(name = "redact_phones", nullable = false)
    @Builder.Default
    private Boolean redactPhones = true;

    @Column(name = "redact_identifiers", nullable = false)
    @Builder.Default
    private Boolean redactIdentifiers = true;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

