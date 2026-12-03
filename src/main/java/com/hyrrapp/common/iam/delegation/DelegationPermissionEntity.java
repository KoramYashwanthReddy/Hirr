package com.hyrrapp.common.iam.delegation;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "iam_delegation_permissions", uniqueConstraints = @UniqueConstraint(name = "uk_iam_delegation_permission", columnNames = {"delegation_id", "canonical_permission"}))
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class DelegationPermissionEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "delegation_id", nullable = false) private Long delegationId;
    @Column(name = "canonical_permission", nullable = false, length = 180) private String canonicalPermission;
}
