package com.hyrrapp.modules.support.incident.communication.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "incident_communication_approvals", indexes = {
        @Index(name = "idx_ica_comm_id", columnList = "communication_id"),
        @Index(name = "idx_ica_reviewer", columnList = "reviewer_user_id"),
        @Index(name = "idx_ica_decided_at", columnList = "decided_at")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentCommunicationApprovalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "communication_id", nullable = false)
    private Long communicationId;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "decision", nullable = false, length = 32)
    private String decision;

    @Column(name = "reviewer_user_id", nullable = false, length = 64)
    private String reviewerUserId;

    @Column(name = "reviewer_name", nullable = false, length = 255)
    private String reviewerName;

    @Column(name = "reviewer_role", length = 64)
    private String reviewerRole;

    @Column(name = "decision_notes", columnDefinition = "TEXT")
    private String decisionNotes;

    @CreationTimestamp
    @Column(name = "decided_at", nullable = false, updatable = false)
    private LocalDateTime decidedAt;
}

