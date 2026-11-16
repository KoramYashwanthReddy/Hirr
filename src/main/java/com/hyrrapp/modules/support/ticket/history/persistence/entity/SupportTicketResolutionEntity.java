package com.hyrrapp.modules.support.ticket.history.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_ticket_resolutions")
@Getter
@Setter
@NoArgsConstructor
public class SupportTicketResolutionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "resolution_id", nullable = false, unique = true, length = 64)
    private String resolutionId;
    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;
    @Column(name = "public_reference", nullable = false, length = 32)
    private String publicReference;
    @Column(name = "resolution_summary", nullable = false, columnDefinition = "TEXT")
    private String resolutionSummary;
    @Column(name = "resolution_category", nullable = false, length = 64)
    private String resolutionCategory;
    @Column(name = "resolution_method", nullable = false, length = 64)
    private String resolutionMethod;
    @Column(name = "resolved_by_user_id", nullable = false)
    private Long resolvedByUserId;
    @Column(name = "resolved_by_email", nullable = false, length = 128)
    private String resolvedByEmail;
    @Column(name = "resolved_by_name", length = 128)
    private String resolvedByName;
    @Column(name = "supporting_evidence_url", length = 255)
    private String supportingEvidenceUrl;
    @Column(name = "resolution_version", nullable = false)
    private int resolutionVersion;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
