package com.hyrrapp.common.iam.governance;

import com.hyrrapp.common.iam.admin.IamAdminModels;
import com.hyrrapp.common.iam.admin.IamAdminRoleChangeRequestRepository;
import com.hyrrapp.common.iam.admin.IamAdminRoleService;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.common.iam.company.IamCompanyAccessService;
import com.hyrrapp.common.iam.company.IamCompanyModels;
import com.hyrrapp.common.iam.explorer.IamAccessAssignmentGovernanceService;
import com.hyrrapp.common.iam.explorer.IamExplorerModels;
import com.hyrrapp.common.iam.explorer.IamM53AssignmentRequestRepository;
import com.hyrrapp.common.iam.matrix.IamM52MappingChangeRequestRepository;
import com.hyrrapp.common.iam.matrix.IamMatrixModels;
import com.hyrrapp.common.iam.matrix.IamRolePermissionMatrixService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.hyrrapp.common.iam.governance.IamGovernanceModels.*;

@Service
@RequiredArgsConstructor
public class IamGovernanceHubService {

    private final JdbcTemplate jdbcTemplate;
    private final IamAdminSecurityService securityService;
    private final IamPolicyGovernanceService policyService;
    private final IamAdminRoleService m51RoleService;
    private final IamRolePermissionMatrixService m52MatrixService;
    private final IamAccessAssignmentGovernanceService m53AssignmentService;
    private final IamCompanyAccessService m54CompanyService;
    private final IamAdminRoleChangeRequestRepository m51Repo;
    private final IamM52MappingChangeRequestRepository m52Repo;
    private final IamM53AssignmentRequestRepository m53Repo;
    private final IamM55PolicyChangeRequestRepository m55Repo;

    public GovernanceHubDashboard getDashboard(Long tenantId, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);

        long policyVersions = policyService.listPolicyVersions(tenantId, actor).size();
        long pendingPolicies = m55Repo.countByStatus(PolicyRequestStatus.PENDING_APPROVAL);
        long myAccessReqs = safeCount("SELECT COUNT(*) FROM iam_access_requests WHERE requester_id = ? AND status IN ('SUBMITTED', 'PENDING_APPROVAL')", actor.getId());
        long unifiedPending = listUnifiedInbox(tenantId, actor).size();
        long activePam = safeCount("SELECT COUNT(*) FROM iam_privileged_sessions WHERE status IN ('ACTIVE', 'ELEVATED')");
        long activeTemporal = safeCount("SELECT COUNT(*) FROM iam_temporal_access_requests WHERE status = 'ACTIVE'");
        long activeCerts = safeCount("SELECT COUNT(*) FROM iam_certification_campaigns WHERE status IN ('ACTIVE', 'IN_PROGRESS')");
        long openRemediations = safeCount("SELECT COUNT(*) FROM iam_remediation_cases WHERE status IN ('OPEN', 'PLAN_SUBMITTED', 'PLAN_APPROVED', 'EXECUTED', 'REOPENED')");
        long activeExceptions = safeCount("SELECT COUNT(*) FROM iam_governance_exceptions WHERE status IN ('APPROVED', 'ACTIVE')");

        return new GovernanceHubDashboard(
                tenantId,
                securityService.isReadOnly(actor),
                true,
                policyVersions,
                pendingPolicies,
                myAccessReqs,
                unifiedPending,
                activePam,
                activeTemporal,
                activeCerts,
                openRemediations,
                activeExceptions,
                "READY",
                "NO_GO",
                List.of(
                        "IAM-R1..IAM-R6 canonical registry activation gates remain NO-GO",
                        "Policy publication, role activation, and assignment provisioning fail closed",
                        "Delegation (Policy V1.0.0) and Redis remain disabled"
                )
        );
    }

    @Transactional(readOnly = true)
    public List<UnifiedApprovalItem> listUnifiedInbox(Long tenantId, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);
        List<UnifiedApprovalItem> items = new ArrayList<>();

        m51Repo.findFiltered(tenantId, IamAdminModels.RoleChangeRequestStatus.PENDING_APPROVAL, null, PageRequest.of(0, 20))
                .forEach(r -> items.add(new UnifiedApprovalItem(
                        "M51_ROLE", r.getId(), r.getRequestCode(), r.getRequestType().name(),
                        r.getNamespace() + ":" + r.getRoleCode(), r.getTenantId(), r.getRequesterId(),
                        r.getStatus().name(), r.getVersion(), r.getRequestedAt()
                )));

        m52Repo.findFiltered(tenantId, IamMatrixModels.ChangeRequestStatus.PENDING_APPROVAL, PageRequest.of(0, 20))
                .forEach(r -> items.add(new UnifiedApprovalItem(
                        "M52_MATRIX", r.getId(), r.getRequestCode(), r.getRequestKind().name(),
                        r.getTargetIdentifier(), r.getTenantId(), r.getRequesterId(),
                        r.getStatus().name(), r.getVersion(), r.getRequestedAt()
                )));

        m53Repo.findFiltered(tenantId, null, IamExplorerModels.AssignmentRequestStatus.PENDING_APPROVAL, PageRequest.of(0, 20))
                .forEach(r -> items.add(new UnifiedApprovalItem(
                        "M53_ASSIGNMENT", r.getId(), r.getRequestCode(), r.getRequestKind().name(),
                        "Principal #" + r.getTargetPrincipalId() + " -> " + r.getTargetRoleOrPermission(),
                        r.getTenantId(), r.getRequesterId(), r.getStatus().name(), r.getVersion(), r.getRequestedAt()
                )));

        m55Repo.findFiltered(tenantId, PolicyRequestStatus.PENDING_APPROVAL, PageRequest.of(0, 20))
                .forEach(r -> items.add(new UnifiedApprovalItem(
                        "M55_POLICY", r.getId(), r.getRequestCode(), r.getRequestKind().name(),
                        r.getPolicyKey() + " (" + r.getTargetVersion() + ")", r.getTenantId(), r.getRequesterId(),
                        r.getStatus().name(), r.getVersion(), r.getRequestedAt()
                )));

        items.sort(Comparator.comparing(UnifiedApprovalItem::requestedAt).reversed());
        return items;
    }

    @Transactional
    public BulkApprovalResult bulkDecide(BulkApprovalRequest request, UserPrincipal actor) {
        securityService.revalidateForMutation(null, actor);
        int succeeded = 0;
        int failed = 0;
        List<String> results = new ArrayList<>();

        for (BulkApprovalDecisionItem item : request.items()) {
            try {
                switch (item.sourceModule()) {
                    case "M51_ROLE" -> m51RoleService.decideRequest(
                            item.requestId(),
                            new IamAdminModels.DecisionRequest(item.expectedVersion(), request.approve(), request.reason(), request.correlationId()),
                            actor
                    );
                    case "M52_MATRIX" -> m52MatrixService.decideChangeRequest(
                            item.requestId(),
                            new IamMatrixModels.MatrixDecisionRequest(item.expectedVersion(), request.approve(), request.reason(), request.correlationId()),
                            actor
                    );
                    case "M53_ASSIGNMENT" -> m53AssignmentService.decideRequest(
                            item.requestId(),
                            new IamExplorerModels.AssignmentDecisionRequest(item.expectedVersion(), request.approve(), request.reason(), request.correlationId()),
                            actor
                    );
                    case "M55_POLICY" -> policyService.decidePolicyRequest(
                            item.requestId(),
                            new PolicyDecisionRequest(item.expectedVersion(), request.approve(), request.reason(), request.correlationId()),
                            actor
                    );
                    default -> throw new IllegalArgumentException("Unsupported approval source module: " + item.sourceModule());
                }
                succeeded++;
                results.add(item.sourceModule() + "#" + item.requestId() + ": OK");
            } catch (Exception ex) {
                failed++;
                results.add(item.sourceModule() + "#" + item.requestId() + ": REJECTED (" + ex.getMessage() + ")");
            }
        }

        return new BulkApprovalResult(request.items().size(), succeeded, failed, results);
    }

    private long safeCount(String sql, Object... args) {
        try {
            Long val = jdbcTemplate.queryForObject(sql, Long.class, args);
            return val != null ? val : 0L;
        } catch (Exception ex) {
            return 0L;
        }
    }
}
