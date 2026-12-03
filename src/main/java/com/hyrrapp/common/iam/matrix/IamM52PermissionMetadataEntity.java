package com.hyrrapp.common.iam.matrix;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "iam_m52_permission_metadata")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IamM52PermissionMetadataEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "permission_key", nullable = false, unique = true, length = 180)
    private String permissionKey;

    @Column(name = "lifecycle_status", nullable = false, length = 24)
    private String lifecycleStatus;

    @Column(name = "protected_permission", nullable = false)
    private boolean protectedPermission;

    @Column(name = "non_delegable", nullable = false)
    private boolean nonDelegable;

    @Column(name = "conditional_rule", length = 300)
    private String conditionalRule;

    @Column(name = "dependency_keys", nullable = false, columnDefinition = "TEXT")
    private String dependencyKeys;

    @Column(name = "conflict_keys", nullable = false, columnDefinition = "TEXT")
    private String conflictKeys;

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
