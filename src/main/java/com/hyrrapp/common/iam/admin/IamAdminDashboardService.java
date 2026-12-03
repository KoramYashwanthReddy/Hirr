package com.hyrrapp.common.iam.admin;

import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.contract.rolepermission.RolePermissionGovernanceService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import static com.hyrrapp.common.iam.admin.IamAdminModels.*;

@Service
@RequiredArgsConstructor
public class IamAdminDashboardService {

    private final JdbcTemplate jdbcTemplate;
    private final IamAdminSecurityService securityService;
    private final IamAdminRoleChangeRequestRepository changeRequestRepository;
    private final IamAdminActivityHistoryRepository activityHistoryRepository;
    private final RoleRegistryService roleRegistryService;
    private final PermissionRegistryService permissionRegistryService;
    private final RolePermissionGovernanceService rolePermissionGovernanceService;

    @Value("${app.redis.enabled:false}")
    private boolean redisEnabled;

    public IamAdminDashboardResponse getDashboard(Long tenantId, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);

        ExecutiveOverview executive = buildExecutiveOverview(tenantId);
        GovernanceOverview governance = buildGovernanceOverview(tenantId);
        OperationalOverview operational = buildOperationalOverview(tenantId);

        return new IamAdminDashboardResponse(
                Instant.now(),
                tenantId,
                tenantId == null ? "PLATFORM" : "COMPANY",
                securityService.isReadOnly(actor),
                true,
                executive,
                governance,
                operational
        );
    }

    private ExecutiveOverview buildExecutiveOverview(Long tenantId) {
        long totalIdentities = queryCount("SELECT COUNT(*) FROM users WHERE deleted = FALSE");
        long activeIdentities = queryCount("SELECT COUNT(*) FROM users WHERE deleted = FALSE AND active = TRUE");
        long inactiveIdentities = queryCount("SELECT COUNT(*) FROM users WHERE deleted = FALSE AND active = FALSE");
        long deletedIdentities = queryCount("SELECT COUNT(*) FROM users WHERE deleted = TRUE");

        List<StatusCount> accountStatusDist = List.of(
                new StatusCount("ACTIVE", activeIdentities),
                new StatusCount("INACTIVE", inactiveIdentities),
                new StatusCount("DELETED", deletedIdentities)
        );

        long persistedCanonicalRoles = queryCountTenantAware(
                "SELECT COUNT(*) FROM iam_canonical_roles",
                "SELECT COUNT(*) FROM iam_canonical_roles WHERE tenant_id = ?",
                tenantId
        );
        long protectedRoles = queryCountTenantAware(
                "SELECT COUNT(*) FROM iam_canonical_roles WHERE protected_role = TRUE",
                "SELECT COUNT(*) FROM iam_canonical_roles WHERE tenant_id = ? AND protected_role = TRUE",
                tenantId
        );

        List<StatusCount> lifecycleDist = List.of(
                new StatusCount("DRAFT", queryCountLifecycle("DRAFT", tenantId)),
                new StatusCount("REVIEWED", queryCountLifecycle("REVIEWED", tenantId)),
                new StatusCount("ACTIVE", queryCountLifecycle("ACTIVE", tenantId)),
                new StatusCount("SUSPENDED", queryCountLifecycle("SUSPENDED", tenantId)),
                new StatusCount("DEPRECATED", queryCountLifecycle("DEPRECATED", tenantId)),
                new StatusCount("RETIRED", queryCountLifecycle("RETIRED", tenantId)),
                new StatusCount("ARCHIVED", queryCountLifecycle("ARCHIVED", tenantId))
        );

        long permissionCount = safePermissionCount();

        DataAvailability assignmentAvail = DataAvailability.AVAILABLE;
        long activeAssignments = 0;
        long expiredAssignments = 0;
        long revokedAssignments = 0;
        try {
            activeAssignments = queryCountTenantAwareStrict(
                    "SELECT COUNT(*) FROM iam_role_assignments WHERE status = 'ACTIVE'",
                    "SELECT COUNT(*) FROM iam_role_assignments WHERE tenant_id = ? AND status = 'ACTIVE'",
                    tenantId
            );
            expiredAssignments = queryCountTenantAwareStrict(
                    "SELECT COUNT(*) FROM iam_role_assignments WHERE status = 'EXPIRED'",
                    "SELECT COUNT(*) FROM iam_role_assignments WHERE tenant_id = ? AND status = 'EXPIRED'",
                    tenantId
            );
            revokedAssignments = queryCountTenantAwareStrict(
                    "SELECT COUNT(*) FROM iam_role_assignments WHERE status = 'REVOKED'",
                    "SELECT COUNT(*) FROM iam_role_assignments WHERE tenant_id = ? AND status = 'REVOKED'",
                    tenantId
            );
        } catch (Exception ex) {
            assignmentAvail = DataAvailability.UNAVAILABLE;
        }

        DataAvailability pamAvail = DataAvailability.AVAILABLE;
        long activePamSessions = 0;
        long pendingElevations = 0;
        long eligiblePrincipals = 0;
        try {
            activePamSessions = queryCountStrict("SELECT COUNT(*) FROM iam_privileged_sessions WHERE status IN ('ACTIVE', 'ELEVATED')");
            pendingElevations = queryCountStrict("SELECT COUNT(*) FROM iam_privileged_access_requests WHERE status = 'PENDING'");
            eligiblePrincipals = queryCountStrict("SELECT COUNT(*) FROM iam_privileged_eligibilities WHERE status = 'ACTIVE'");
        } catch (Exception ex) {
            pamAvail = DataAvailability.UNAVAILABLE;
        }

        long pendingRoleChangeReqs = tenantId == null
                ? changeRequestRepository.countByStatus(RoleChangeRequestStatus.PENDING_APPROVAL)
                : changeRequestRepository.countByTenantIdAndStatus(tenantId, RoleChangeRequestStatus.PENDING_APPROVAL);
        long pendingRegistryReqs = queryCountTenantAware(
                "SELECT COUNT(*) FROM iam_role_registry_governance_requests WHERE status = 'PENDING'",
                "SELECT COUNT(*) FROM iam_role_registry_governance_requests WHERE tenant_id = ? AND status = 'PENDING'",
                tenantId
        );
        long pendingAccessReqs = queryCount("SELECT COUNT(*) FROM iam_access_requests WHERE status = 'PENDING'");
        long pendingDualControl = queryCount("SELECT COUNT(*) FROM iam_dual_control_requests WHERE status = 'PENDING'");
        long pendingGovernanceApprovals = pendingRoleChangeReqs + pendingRegistryReqs + pendingAccessReqs + pendingDualControl;

        DataAvailability riskAvail = DataAvailability.AVAILABLE;
        long openRiskFindings = 0;
        long criticalRiskFindings = 0;
        long verifiedControls = 0;
        long unverifiedControls = 0;
        try {
            openRiskFindings = queryCountStrict("SELECT COUNT(*) FROM iam_access_risk_findings WHERE status IN ('OPEN', 'ACKNOWLEDGED', 'IN_REMEDIATION')");
            criticalRiskFindings = queryCountStrict("SELECT COUNT(*) FROM iam_access_risk_findings WHERE status IN ('OPEN', 'ACKNOWLEDGED', 'IN_REMEDIATION') AND severity = 'CRITICAL'");
            verifiedControls = queryCountStrict("SELECT COUNT(*) FROM iam_compliance_controls WHERE effectiveness_status IN ('EFFECTIVE', 'VERIFIED')");
            unverifiedControls = queryCountStrict("SELECT COUNT(*) FROM iam_compliance_controls WHERE effectiveness_status NOT IN ('EFFECTIVE', 'VERIFIED')");
        } catch (Exception ex) {
            riskAvail = DataAvailability.UNAVAILABLE;
        }

        List<ActivityItem> recentActivity = loadRecentActivity(tenantId);

        return new ExecutiveOverview(
                totalIdentities,
                accountStatusDist,
                Role.values().length,
                com.hyrrapp.modules.company.entity.CompanyRole.values().length,
                persistedCanonicalRoles,
                protectedRoles,
                lifecycleDist,
                permissionCount,
                activeAssignments,
                expiredAssignments,
                revokedAssignments,
                activePamSessions,
                pendingElevations,
                eligiblePrincipals,
                pendingGovernanceApprovals,
                openRiskFindings,
                criticalRiskFindings,
                verifiedControls,
                unverifiedControls,
                assignmentAvail,
                pamAvail,
                riskAvail,
                recentActivity
        );
    }

    private GovernanceOverview buildGovernanceOverview(Long tenantId) {
        DataAvailability certAvail = DataAvailability.AVAILABLE;
        long activeCampaigns = 0;
        long pendingCertItems = 0;
        long completedCampaigns = 0;
        try {
            activeCampaigns = queryCountStrict("SELECT COUNT(*) FROM iam_certification_campaigns WHERE status IN ('ACTIVE', 'IN_PROGRESS')");
            pendingCertItems = queryCountStrict("SELECT COUNT(*) FROM iam_certification_items WHERE decision = 'PENDING'");
            completedCampaigns = queryCountStrict("SELECT COUNT(*) FROM iam_certification_campaigns WHERE status IN ('COMPLETED', 'COMPLETED_PENDING_REMEDIATION')");
        } catch (Exception ex) {
            certAvail = DataAvailability.UNAVAILABLE;
        }

        DataAvailability remAvail = DataAvailability.AVAILABLE;
        long openRemediationCases = 0;
        long escalatedRemediationCases = 0;
        long activeExceptions = 0;
        long expiringExceptions = 0;
        try {
            openRemediationCases = queryCountStrict("SELECT COUNT(*) FROM iam_remediation_cases WHERE status IN ('OPEN', 'PLAN_SUBMITTED', 'PLAN_APPROVED', 'EXECUTED', 'REOPENED')");
            escalatedRemediationCases = queryCountStrict("SELECT COUNT(*) FROM iam_remediation_cases WHERE status = 'ESCALATED'");
            activeExceptions = queryCountStrict("SELECT COUNT(*) FROM iam_governance_exceptions WHERE status IN ('APPROVED', 'ACTIVE')");
            Instant soon = Instant.now().plus(7, ChronoUnit.DAYS);
            Long expSoon = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM iam_governance_exceptions WHERE status IN ('APPROVED', 'ACTIVE') AND expires_at <= ?",
                    Long.class,
                    java.sql.Timestamp.from(soon)
            );
            expiringExceptions = expSoon != null ? expSoon : 0L;
        } catch (Exception ex) {
            remAvail = DataAvailability.UNAVAILABLE;
        }

        DataAvailability sodAvail = DataAvailability.AVAILABLE;
        long openSodConflicts = 0;
        long activeSodRules = 0;
        try {
            openSodConflicts = queryCountStrict("SELECT COUNT(*) FROM iam_sod_conflicts WHERE status IN ('OPEN', 'UNDER_INVESTIGATION')");
            activeSodRules = queryCountStrict("SELECT COUNT(*) FROM iam_sod_rules WHERE active = TRUE");
        } catch (Exception ex) {
            sodAvail = DataAvailability.UNAVAILABLE;
        }

        DataAvailability tempAvail = DataAvailability.AVAILABLE;
        long activeTemporal = 0;
        long expiringTemporal24h = 0;
        long pendingTemporal = 0;
        try {
            activeTemporal = queryCountStrict("SELECT COUNT(*) FROM iam_temporal_access_requests WHERE status = 'ACTIVE'");
            pendingTemporal = queryCountStrict("SELECT COUNT(*) FROM iam_temporal_access_requests WHERE status = 'PENDING'");
            Instant in24h = Instant.now().plus(24, ChronoUnit.HOURS);
            Long exp24 = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM iam_temporal_access_requests WHERE status = 'ACTIVE' AND expires_at <= ?",
                    Long.class,
                    java.sql.Timestamp.from(in24h)
            );
            expiringTemporal24h = exp24 != null ? exp24 : 0L;
        } catch (Exception ex) {
            tempAvail = DataAvailability.UNAVAILABLE;
        }

        long openJmlCases = queryCount("SELECT COUNT(*) FROM iam_jml_cases WHERE status NOT IN ('VERIFIED_CLOSED', 'CANCELLED')");
        long unverifiedMappings = queryCountTenantAware(
                "SELECT COUNT(*) FROM iam_legacy_role_mappings WHERE verification_state = 'UNVERIFIED'",
                "SELECT COUNT(*) FROM iam_legacy_role_mappings WHERE tenant_id = ? AND verification_state = 'UNVERIFIED'",
                tenantId
        );
        long unverifiedControls = queryCount("SELECT COUNT(*) FROM iam_compliance_controls WHERE control_status <> 'VERIFIED'");

        List<String> blockers = new ArrayList<>();
        blockers.add("IAM-R1: Canonical role registry production activation remains NO-GO");
        blockers.add("IAM-R2: Role-permission authority persistence (Modules 16-17) remains NO-GO");
        blockers.add("IAM-R3: Canonical-person independent verifier not yet integrated");
        blockers.add("IAM-R4: Active governance enrollments must be provisioned via controlled runbook");
        blockers.add("IAM-R5: Effective-permission enforcement parity across services unverified");
        blockers.add("IAM-R6: CI PostgreSQL container verification required for V1_29..V1_34");

        return new GovernanceOverview(
                activeCampaigns,
                pendingCertItems,
                completedCampaigns,
                openRemediationCases,
                escalatedRemediationCases,
                activeExceptions,
                expiringExceptions,
                openSodConflicts,
                activeSodRules,
                activeTemporal,
                expiringTemporal24h,
                pendingTemporal,
                openJmlCases,
                unverifiedMappings,
                unverifiedControls,
                blockers,
                certAvail,
                remAvail,
                sodAvail,
                tempAvail
        );
    }

    private OperationalOverview buildOperationalOverview(Long tenantId) {
        RoleRegistryDtos.Readiness roleReadiness = roleRegistryService.readiness();
        String rolePermStatus = rolePermissionGovernanceService.overview().status().name();

        long pendingOutbox = queryCount("SELECT COUNT(*) FROM processing_outbox_events WHERE status IN ('PENDING', 'RETRYING')");
        long failedOutbox = queryCount("SELECT COUNT(*) FROM processing_outbox_events WHERE status IN ('FAILED', 'DEAD_LETTER')");
        long activeEnrollments = queryCount("SELECT COUNT(*) FROM iam_governance_enrollments WHERE status = 'ACTIVE'");

        List<RecoveryGateStatus> gates = List.of(
                new RecoveryGateStatus("IAM-R1", "Canonical Role & Permission Registries", "UNVERIFIED", roleReadiness.decision() + " — " + roleReadiness.blockedControls().size() + " blocked controls"),
                new RecoveryGateStatus("IAM-R2", "Role-Permission & Constraint Authority", "BLOCKED", "RolePermissionGovernance status: " + rolePermStatus),
                new RecoveryGateStatus("IAM-R3", "Canonical-Person Independent Verifier", "BLOCKED", "RoleRegistryAuthorityService.activate fails closed"),
                new RecoveryGateStatus("IAM-R4", "Persisted Governance Enrollments", activeEnrollments > 0 ? "VERIFIED" : "UNVERIFIED", "Active enrollments: " + activeEnrollments),
                new RecoveryGateStatus("IAM-R5", "Cross-Service Effective-Permission Parity", "UNVERIFIED", "Distributed enforcement shadow mode only"),
                new RecoveryGateStatus("IAM-R6", "CI PostgreSQL Migration & Concurrency Gate", "UNVERIFIED", "Requires Testcontainers PostgreSQL verification in CI")
        );

        return new OperationalOverview(
                "UP_FAIL_CLOSED",
                roleReadiness.decision(),
                rolePermStatus,
                redisEnabled ? "REDIS_ACTIVE" : "DB_FALLBACK_REDIS_DISABLED",
                failedOutbox == 0 ? "READY" : "DEGRADED",
                "NO_GO",
                false,
                redisEnabled,
                pendingOutbox,
                failedOutbox,
                activeEnrollments,
                gates,
                roleReadiness.blockedControls()
        );
    }

    private List<ActivityItem> loadRecentActivity(Long tenantId) {
        var page = activityHistoryRepository.findFiltered(
                tenantId,
                null,
                null,
                org.springframework.data.domain.PageRequest.of(0, 12)
        );
        return page.getContent().stream()
                .map(e -> new ActivityItem(
                        e.getEventCode(),
                        "IAM_M51",
                        securityService.maskActorId(e.getActorId()),
                        e.getActorRole(),
                        e.getActionType(),
                        e.getTargetType(),
                        e.getTargetId(),
                        e.getOutcome(),
                        e.getReason(),
                        e.getOccurredAt()
                ))
                .toList();
    }

    private long safePermissionCount() {
        try {
            return permissionRegistryService.definitions().size();
        } catch (Exception ex) {
            return 0L;
        }
    }

    private long queryCountLifecycle(String lifecycle, Long tenantId) {
        return queryCountTenantAware(
                "SELECT COUNT(*) FROM iam_canonical_roles WHERE lifecycle = '" + lifecycle + "'",
                "SELECT COUNT(*) FROM iam_canonical_roles WHERE tenant_id = ? AND lifecycle = '" + lifecycle + "'",
                tenantId
        );
    }

    private long queryCount(String sql) {
        try {
            Long val = jdbcTemplate.queryForObject(sql, Long.class);
            return val != null ? val : 0L;
        } catch (Exception ex) {
            return 0L;
        }
    }

    private long queryCountStrict(String sql) {
        Long val = jdbcTemplate.queryForObject(sql, Long.class);
        return val != null ? val : 0L;
    }

    private long queryCountTenantAware(String platformSql, String tenantSql, Long tenantId) {
        try {
            return queryCountTenantAwareStrict(platformSql, tenantSql, tenantId);
        } catch (Exception ex) {
            return 0L;
        }
    }

    private long queryCountTenantAwareStrict(String platformSql, String tenantSql, Long tenantId) {
        Long val = tenantId == null
                ? jdbcTemplate.queryForObject(platformSql, Long.class)
                : jdbcTemplate.queryForObject(tenantSql, Long.class, tenantId);
        return val != null ? val : 0L;
    }
}
