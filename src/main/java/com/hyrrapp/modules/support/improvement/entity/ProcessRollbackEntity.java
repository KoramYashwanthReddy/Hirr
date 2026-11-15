package com.hyrrapp.modules.support.improvement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "qip_process_rollbacks")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProcessRollbackEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rollback_id", nullable = false, unique = true, length = 64)
    private String rollbackId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "initiative_id", referencedColumnName = "initiative_id", nullable = false)
    private ProcessInitiativeEntity initiative;

    @Column(name = "rollback_reason", nullable = false, columnDefinition = "TEXT")
    private String rollbackReason;

    @Column(name = "actor_id", nullable = false)
    private Long actorId;

    @Column(name = "actor_name", length = 128)
    private String actorName;

    @Column(name = "rollback_timestamp", nullable = false)
    @Builder.Default
    private LocalDateTime rollbackTimestamp = LocalDateTime.now();

    @Column(name = "outcome_notes", columnDefinition = "TEXT")
    private String outcomeNotes;
}

