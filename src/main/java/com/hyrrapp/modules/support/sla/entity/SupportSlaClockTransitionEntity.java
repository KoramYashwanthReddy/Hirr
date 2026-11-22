package com.hyrrapp.modules.support.sla.entity;

import com.hyrrapp.modules.support.sla.dto.SlaClockState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_sla_clock_transitions", indexes =
        @Index(name = "idx_sla_clock_trans_clock", columnList = "clock_id"))
@Getter
@Setter
@NoArgsConstructor
public class SupportSlaClockTransitionEntity {
    @Id
    @Column(length = 64)
    private String id;
    @Column(name = "clock_id", nullable = false, length = 64)
    private String clockId;
    @Enumerated(EnumType.STRING)
    @Column(name = "from_state", length = 32)
    private SlaClockState fromState;
    @Enumerated(EnumType.STRING)
    @Column(name = "to_state", nullable = false, length = 32)
    private SlaClockState toState;
    @Column(length = 256)
    private String reason;
    @Column(name = "transitioned_at", nullable = false)
    private Instant transitionedAt;
    @Column(length = 128)
    private String actor;
    @Column(name = "accumulated_business_minutes", nullable = false)
    private long accumulatedBusinessMinutes;
}
