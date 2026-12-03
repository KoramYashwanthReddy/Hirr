package com.hyrrapp.common.contract.role;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name = "iam_canonical_role_versions")
@Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CanonicalRoleVersionEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "role_id", nullable = false, updatable = false) private Long roleId;
    @Column(nullable = false, updatable = false) private long revision;
    @Column(nullable = false, columnDefinition = "TEXT", updatable = false) private String snapshot;
    @Column(name = "actor_id", nullable = false, updatable = false) private Long actorId;
    @Column(nullable = false, length = 500, updatable = false) private String reason;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
}
