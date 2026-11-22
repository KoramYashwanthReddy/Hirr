package com.hyrrapp.modules.support.sla.deadline.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_sla_deadline_history", indexes =
        @Index(name = "idx_sla_dl_hist_dl", columnList = "deadline_id"))
@Getter
@Setter
@NoArgsConstructor
public class SupportSlaDeadlineHistoryEntity {
    @Id
    @Column(length = 64)
    private String id;
    @Column(name = "deadline_id", nullable = false, length = 64)
    private String deadlineId;
    @Column(name = "previous_deadline")
    private Instant previousDeadline;
    @Column(name = "new_deadline", nullable = false)
    private Instant newDeadline;
    @Column(name = "recalculation_reason", nullable = false, length = 256)
    private String recalculationReason;
    @Column(name = "trigger_event", nullable = false, length = 64)
    private String triggerEvent;
    @Column(name = "recalculated_by", nullable = false, length = 128)
    private String recalculatedBy;
    @Column(name = "recalculated_at", nullable = false)
    private Instant recalculatedAt;
}
