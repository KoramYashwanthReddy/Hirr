package com.hyrrapp.common.contract.governance;
import jakarta.persistence.*; import lombok.*; import java.time.Instant;
@Entity @Table(name="iam_governance_enrollments") @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class GovernanceEnrollmentEntity {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="principal_id",nullable=false) private Long principalId; @Column(name="tenant_id") private Long tenantId;
 @Column(name="authority_type",nullable=false,length=32) @Enumerated(EnumType.STRING) private AuthorityType authorityType;
 @Column(name="scope_type",nullable=false,length=16) @Enumerated(EnumType.STRING) private ScopeType scopeType;
 @Column(name="policy_version",nullable=false,length=80) private String policyVersion; @Column(name="approval_reference",nullable=false,length=160) private String approvalReference;
 @Column(name="valid_from",nullable=false) private Instant validFrom; @Column(name="valid_until") private Instant validUntil;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=16) private Status status; @Column(name="revoked_at") private Instant revokedAt; @Column(name="revoked_by") private Long revokedBy; @Column(name="revocation_reason",length=500) private String revocationReason; @Version private long version;
 public enum AuthorityType { PLATFORM_GOVERNANCE,IAM_GOVERNANCE,SECURITY_GOVERNANCE,COMPANY_GOVERNANCE } public enum ScopeType { PLATFORM,COMPANY } public enum Status { PENDING,ACTIVE,SUSPENDED,REVOKED,EXPIRED }
}
