package com.hyrrapp.modules.support.experience.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "cx_repeat_contacts", uniqueConstraints = {
    @UniqueConstraint(name = "uq_cxrc_subsequent_ticket", columnNames = {"subsequent_ticket_reference"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RepeatContactEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "repeat_id", nullable = false, unique = true, length = 64)
    private String repeatId;

    @Column(name = "original_ticket_reference", nullable = false, length = 32)
    private String originalTicketReference;

    @Column(name = "original_ticket_id")
    private Long originalTicketId;

    @Column(name = "subsequent_ticket_reference", nullable = false, length = 32)
    private String subsequentTicketReference;

    @Column(name = "subsequent_ticket_id")
    private Long subsequentTicketId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "customer_email", nullable = false, length = 128)
    private String customerEmail;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "company_name", length = 255)
    private String companyName;

    @Column(name = "matching_method", nullable = false, length = 64)
    private String matchingMethod; // EXPLICIT_LINK, SAME_CATEGORY_WINDOW, REOPENED_FOLLOWUP, SAME_CONTACT_REASON

    @Column(name = "matching_confidence", nullable = false, length = 32)
    @Builder.Default
    private String matchingConfidence = "HIGH"; // CONFIRMED_REPEAT, HIGH, MEDIUM, LOW

    @Column(name = "matching_reason", nullable = false, columnDefinition = "TEXT")
    private String matchingReason;

    @Column(name = "elapsed_hours", nullable = false)
    private Double elapsedHours;

    @Column(name = "policy_version", nullable = false, length = 32)
    @Builder.Default
    private String policyVersion = "v1.0";

    @Column(name = "is_resolution_failure", nullable = false)
    @Builder.Default
    private Boolean isResolutionFailure = false; // Repeat contact is NOT automatically a failure!

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "DETECTED"; // DETECTED, CONFIRMED, REVISED, DISMISSED

    @Column(name = "detection_timestamp", nullable = false)
    @Builder.Default
    private LocalDateTime detectionTimestamp = LocalDateTime.now();

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @OneToMany(mappedBy = "repeatContact", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<RepeatContactCorrectionEntity> corrections = new ArrayList<>();
}

