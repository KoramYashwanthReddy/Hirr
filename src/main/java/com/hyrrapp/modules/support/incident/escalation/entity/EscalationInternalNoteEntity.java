package com.hyrrapp.modules.support.incident.escalation.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "escalation_internal_notes",
        indexes = {
                @Index(name = "idx_ein_escalation_id", columnList = "escalation_id"),
                @Index(name = "idx_ein_complaint_id", columnList = "complaint_id"),
                @Index(name = "idx_ein_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationInternalNoteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "escalation_id")
    private Long escalationId;

    @Column(name = "complaint_id")
    private Long complaintId;

    @Column(name = "note_type", nullable = false, length = 64)
    @Builder.Default
    private String noteType = "INTERNAL_REVIEW";

    @Column(name = "is_confidential", nullable = false)
    @Builder.Default
    private Boolean isConfidential = false;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "author_id", nullable = false, length = 64)
    private String authorId;

    @Column(name = "author_name", nullable = false)
    private String authorName;

    @Column(name = "author_role", length = 64)
    private String authorRole;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

