package com.hyrrapp.modules.billing.contract.entity;

import com.hyrrapp.modules.billing.contract.domain.ContractAction;
import com.hyrrapp.modules.billing.contract.domain.ContractStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "enterprise_contract_history", indexes = {
        @Index(name = "idx_contract_hist_contract", columnList = "contract_id, created_at DESC"),
        @Index(name = "idx_contract_hist_action", columnList = "action")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContractHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_id", nullable = false)
    private Long contractId;

    @Column(name = "version_id")
    private Long versionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private ContractAction action;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_email", length = 150)
    private String actorEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 30)
    private ContractStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", length = 30)
    private ContractStatus newStatus;

    @Column(length = 500)
    private String reason;

    @Column(length = 2000)
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
