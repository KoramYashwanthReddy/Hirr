package com.hyrrapp.modules.support.workload.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.persistence.Index;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_agent_availabilities", indexes =
        @Index(name = "idx_agent_availability_company_status", columnList = "company_scope, status"))
@Getter @Setter @NoArgsConstructor
public class AgentAvailabilityEntity {
    @Id @Column(name = "agent_user_id") private Long agentUserId;
    @Column(name = "display_name", nullable = false, length = 200) private String displayName;
    @Column(name = "email", nullable = false, length = 255) private String email;
    @Column(name = "role", nullable = false, length = 80) private String role;
    @Column(name = "company_scope", nullable = false, length = 100) private String companyScope;
    @Column(name = "status", nullable = false, length = 20) private String status;
    @Column(name = "status_reason", length = 500) private String statusReason;
    @Column(name = "max_capacity", nullable = false) private int maxCapacity;
    @Column(name = "last_updated_at", nullable = false) private Instant lastUpdatedAt;
    @Column(name = "updated_by_user_id") private Long updatedByUserId;
    @Version @Column(name = "version", nullable = false) private Long version;
}
