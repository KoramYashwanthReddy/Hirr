package com.hyrrapp.common.contract.role;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name = "iam_legacy_role_mappings")
@Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LegacyRoleMappingEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "role_id", nullable = false, updatable = false) private Long roleId;
    @Column(name = "tenant_id", updatable = false) private Long tenantId;
    @Column(nullable = false, length = 160, updatable = false) private String source;
    @Column(name = "legacy_code", nullable = false, length = 160, updatable = false) private String legacyCode;
    @Column(nullable = false, length = 500) private String provenance;
    @Column(name = "verification_state", nullable = false, length = 20) private String verificationState;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
}
