package com.hyrrapp.modules.support.monitoring.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_investigation_notes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvestigationNoteEntity {

    @Id
    @Column(name = "note_id", length = 64)
    private String noteId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "investigation_id", nullable = false)
    private AutomationInvestigationEntity investigation;

    @Column(name = "author", length = 100, nullable = false)
    private String author;

    @Column(name = "note_type", length = 32, nullable = false)
    private String noteType; // NOTE, DIAGNOSTIC_FINDING, ROOT_CAUSE, MITIGATION, STATUS_CHANGE

    @Column(name = "content", columnDefinition = "TEXT", nullable = false)
    private String content;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (noteType == null) noteType = "NOTE";
    }
}

