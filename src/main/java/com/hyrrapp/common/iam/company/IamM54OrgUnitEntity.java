package com.hyrrapp.common.iam.company;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.company.IamCompanyModels.OrgUnitType;

@Entity
@Table(name = "iam_m54_org_units")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IamM54OrgUnitEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "parent_unit_id")
    private Long parentUnitId;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit_type", nullable = false, length = 24)
    private OrgUnitType unitType;

    @Column(name = "unit_code", nullable = false, length = 64)
    private String unitCode;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Column(name = "description", nullable = false, length = 500)
    private String description;

    @Column(name = "status", nullable = false, length = 24)
    private String status;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
        if (description == null) description = "";
        if (status == null) status = "ACTIVE";
    }
}
