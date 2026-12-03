package com.hyrrapp.common.iam.company;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "iam_m54_org_unit_members")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IamM54OrgUnitMemberEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "org_unit_id", nullable = false)
    private Long orgUnitId;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "principal_id", nullable = false)
    private Long principalId;

    @Column(name = "org_role", nullable = false, length = 64)
    private String orgRole;

    @Column(name = "status", nullable = false, length = 24)
    private String status;

    @Column(name = "assigned_by")
    private Long assignedBy;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @PrePersist
    void onCreate() {
        if (assignedAt == null) assignedAt = Instant.now();
        if (status == null) status = "ACTIVE";
    }
}
