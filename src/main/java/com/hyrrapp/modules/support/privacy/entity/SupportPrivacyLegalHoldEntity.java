package com.hyrrapp.modules.support.privacy.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "support_privacy_legal_holds", indexes = {
    @Index(name = "idx_splh_hold_id", columnList = "holdId"),
    @Index(name = "idx_splh_target", columnList = "targetResourceType, targetIdentifier"),
    @Index(name = "idx_splh_status", columnList = "status"),
    @Index(name = "idx_splh_company_scope", columnList = "companyScope")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportPrivacyLegalHoldEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "hold_id", nullable = false, unique = true, length = 64)
    private String holdId;

    @Column(name = "hold_name", nullable = false, length = 128)
    private String holdName;

    @Column(name = "target_resource_type", nullable = false, length = 64)
    private String targetResourceType; // SUPPORT_TICKETS, ATTACHMENTS, CUSTOMER_RECORDS, ALL

    @Column(name = "target_identifier", nullable = false, length = 255)
    private String targetIdentifier; // Specific ticketId, customerId/email, or '*' for entire company

    @Column(name = "company_scope", nullable = false, length = 128)
    private String companyScope;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "initiator_email", nullable = false, length = 255)
    private String initiatorEmail;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "ACTIVE"; // ACTIVE, RELEASED

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "released_at")
    private Instant releasedAt;

    @Column(name = "released_by", length = 64)
    private String releasedBy;

    @Column(name = "release_notes", columnDefinition = "TEXT")
    private String releaseNotes;
}

