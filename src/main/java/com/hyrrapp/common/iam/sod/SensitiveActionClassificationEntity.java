package com.hyrrapp.common.iam.sod;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.sod.SodModels.ActionClassification;

@Entity
@Table(name = "iam_sensitive_action_classifications")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SensitiveActionClassificationEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "action_code", nullable = false, unique = true, length = 80) private String actionCode;
    @Column(name = "action_name", nullable = false, length = 160) private String actionName;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private ActionClassification classification;
    @Column(name = "required_approvers", nullable = false) private int requiredApprovers;
    @Column(name = "requires_security_governance", nullable = false) private boolean requiresSecurityGovernance;
    @Column(name = "policy_version", nullable = false, length = 40) private String policyVersion;
    @Column(nullable = false, length = 20) @Builder.Default private String status = "ACTIVE";
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
}
