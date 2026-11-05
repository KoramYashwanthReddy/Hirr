package com.hyrrapp.modules.messaging.reliability.entity;

import com.hyrrapp.modules.messaging.reliability.enums.InconsistencySeverity;
import com.hyrrapp.modules.messaging.reliability.enums.InconsistencyType;
import com.hyrrapp.modules.messaging.reliability.enums.RepairAction;
import com.hyrrapp.modules.messaging.reliability.enums.RepairStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "event_reconciliation_items", indexes = {
        @Index(name = "idx_rec_items_run", columnList = "run_id"),
        @Index(name = "idx_rec_items_event_id", columnList = "event_id"),
        @Index(name = "idx_rec_items_type_status", columnList = "inconsistency_type, repair_status")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventReconciliationItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, length = 64)
    private String runId;

    @Column(name = "item_ref", nullable = false, length = 64)
    private String itemRef;

    @Enumerated(EnumType.STRING)
    @Column(name = "inconsistency_type", nullable = false, length = 64)
    private InconsistencyType inconsistencyType;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private InconsistencySeverity severity = InconsistencySeverity.HIGH;

    @Column(name = "event_id")
    private String eventId;

    @Column(name = "event_type", length = 100)
    private String eventType;

    @Column(name = "source_table", length = 64)
    private String sourceTable;

    @Column(name = "source_record_id")
    private Long sourceRecordId;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Enumerated(EnumType.STRING)
    @Column(name = "repair_action", length = 64)
    @Builder.Default
    private RepairAction repairAction = RepairAction.NONE;

    @Enumerated(EnumType.STRING)
    @Column(name = "repair_status", nullable = false, length = 32)
    @Builder.Default
    private RepairStatus repairStatus = RepairStatus.PENDING;

    @Column(name = "repaired_at")
    private LocalDateTime repairedAt;

    @Column(name = "repaired_by", length = 100)
    private String repairedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

