package com.hyrrapp.modules.support.workload.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_agent_availability_history", indexes = {
        @Index(name = "idx_agent_availability_history_agent_created", columnList = "agent_user_id, created_at, id")
})
@Immutable
@Getter @Setter @NoArgsConstructor
public class AgentAvailabilityHistoryEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "agent_user_id", nullable = false) private Long agentUserId;
    @Column(name = "previous_status", length = 20) private String previousStatus;
    @Column(name = "new_status", nullable = false, length = 20) private String newStatus;
    @Column(name = "reason", length = 500) private String reason;
    @Column(name = "actor_user_id", nullable = false) private Long actorUserId;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
}
