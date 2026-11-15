package com.hyrrapp.modules.support.security.operations.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_security_incident_notes", indexes = {
    @Index(name = "idx_sec_inc_notes_ref", columnList = "incident_reference")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportIncidentNoteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "incident_reference", nullable = false, length = 64)
    private String incidentReference;

    @Column(name = "author", nullable = false, length = 128)
    private String author;

    @Column(name = "note_category", nullable = false, length = 64)
    @Builder.Default
    private String noteCategory = "INVESTIGATION";

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "is_restricted", nullable = false)
    @Builder.Default
    private Boolean isRestricted = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}

