package com.hyrrapp.modules.fraudqueue.entity;

import com.hyrrapp.modules.fraudqueue.model.NoteType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "fraud_investigation_notes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudInvestigationNoteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_id", nullable = false)
    private FraudInvestigationCaseEntity investigationCase;

    @Column(name = "author_user_id", nullable = false)
    private Long authorUserId;

    @Column(name = "author_email", length = 255)
    private String authorEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "note_type", nullable = false, length = 32)
    @Builder.Default
    private NoteType noteType = NoteType.ANALYSIS;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "structured_findings_json", columnDefinition = "TEXT")
    private String structuredFindingsJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
