package com.hyrrapp.common.iam.explorer;

import com.hyrrapp.common.contract.effectivepermission.EffectivePermissionModels;
import com.hyrrapp.common.contract.effectivepermission.EffectivePermissionService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.common.iam.matrix.IamMatrixModels;
import com.hyrrapp.common.iam.matrix.IamPermissionCatalogService;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

import static com.hyrrapp.common.iam.explorer.IamExplorerModels.*;

@Service
@RequiredArgsConstructor
public class IamEffectiveAccessService {

    private final EffectivePermissionService effectivePermissionService;
    private final IamPermissionCatalogService catalogService;
    private final IamAdminSecurityService securityService;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public EffectiveAccessAnalysisResponse analyzeEffectiveAccess(
            long principalId,
            Long tenantId,
            UserPrincipal actor
    ) {
        securityService.requireReadAccess(tenantId, actor);
        User principal = userRepository.findById(principalId)
                .orElseThrow(() -> new BadRequestException("Principal not found: " + principalId));

        EffectivePermissionModels.ScopeType scope = tenantId == null
                ? EffectivePermissionModels.ScopeType.PLATFORM
                : EffectivePermissionModels.ScopeType.COMPANY;

        EffectivePermissionModels.Resolution resolution;
        try {
            resolution = effectivePermissionService.resolve(
                    new EffectivePermissionModels.AuthorizationRequest(
                            "m53-eff-" + principalId,
                            principalId,
                            tenantId,
                            "iam.effective.inspect",
                            scope,
                            null,
                            null,
                            null,
                            "m53-corr-" + principalId,
                            EffectivePermissionModels.EvaluationMode.PERMISSION_INSPECTION,
                            null,
                            "1.0"
                    ),
                    actor
            );
        } catch (Exception ex) {
            resolution = new EffectivePermissionModels.Resolution(
                    principalId, tenantId, scope, List.of(), List.of(), List.of(), List.of(),
                    List.of(), List.of("Effective permission engine unavailable"),
                    EffectivePermissionModels.ResolutionStatus.INDETERMINATE, "v1", List.of(ex.getMessage())
            );
        }

        Map<String, EffectivePermissionModels.Contribution> allowByPerm = new HashMap<>();
        for (EffectivePermissionModels.Contribution c : resolution.allows()) {
            allowByPerm.putIfAbsent(c.permission().toLowerCase(Locale.ROOT), c);
        }
        Map<String, EffectivePermissionModels.Contribution> denyByPerm = new HashMap<>();
        for (EffectivePermissionModels.Contribution c : resolution.denies()) {
            denyByPerm.putIfAbsent(c.permission().toLowerCase(Locale.ROOT), c);
        }

        boolean engineResolved = resolution.status() == EffectivePermissionModels.ResolutionStatus.RESOLVED;
        List<EffectivePermissionEntry> entries = new ArrayList<>();

        for (IamMatrixModels.PermissionCatalogItem item : catalogService.buildCatalogItems()) {
            String keyLower = item.permissionKey().toLowerCase(Locale.ROOT);
            EffectivePermissionModels.Contribution deny = denyByPerm.get(keyLower);
            EffectivePermissionModels.Contribution allow = allowByPerm.get(keyLower);

            EffectiveDecisionState state;
            boolean direct = false;
            boolean inherited = false;
            List<String> path = List.of();
            String sourceRef = null;
            String explanation;

            if (deny != null) {
                state = EffectiveDecisionState.DENY;
                path = deny.rolePath() != null ? deny.rolePath() : List.of();
                sourceRef = deny.sourceReference();
                explanation = "Explicit deny from " + deny.sourceType() + ": " + deny.reason();
            } else if (!engineResolved) {
                state = EffectiveDecisionState.UNRESOLVED;
                explanation = "Resolution status is " + resolution.status().name() + "; partial or unverified state cannot grant ALLOW.";
            } else if (allow != null) {
                path = allow.rolePath() != null ? allow.rolePath() : List.of();
                inherited = path.size() > 1;
                direct = !inherited;
                sourceRef = allow.sourceReference();
                if (item.conditional()) {
                    state = EffectiveDecisionState.CONDITIONAL;
                    explanation = "Conditional permission (" + item.conditionalRule() + ") from " + allow.sourceType();
                } else {
                    state = EffectiveDecisionState.ALLOW;
                    explanation = "Resolved ALLOW via " + allow.sourceType() + " (" + allow.sourceReference() + ")";
                }
            } else {
                state = EffectiveDecisionState.NOT_ASSIGNED;
                explanation = "No active role assignment or direct permission grant covers this permission.";
            }

            entries.add(new EffectivePermissionEntry(
                    item.permissionKey(),
                    item.domain(),
                    item.namespace(),
                    state,
                    direct,
                    inherited,
                    path,
                    deny != null,
                    item.conditional(),
                    item.protectedPermission(),
                    scope.name(),
                    tenantId,
                    sourceRef,
                    explanation,
                    null
            ));
        }

        Map<String, List<EffectivePermissionEntry>> grouped = entries.stream()
                .collect(Collectors.groupingBy(EffectivePermissionEntry::domain, TreeMap::new, Collectors.toList()));

        List<String> notes = new ArrayList<>(resolution.restrictions());
        notes.addAll(resolution.failures());
        notes.add("Policy V1.0.0: Partial or unresolved calculations never produce authoritative ALLOW decisions.");

        return new EffectiveAccessAnalysisResponse(
                principalId,
                securityService.maskEmail(principal.getEmail()),
                tenantId,
                scope.name(),
                resolution.status().name(),
                "POLICY-V1.0.0",
                resolution.versionVector(),
                engineResolved ? "COMPLETE" : "INCOMPLETE_OR_NO_GO",
                true,
                grouped,
                entries,
                notes
        );
    }

    @Transactional(readOnly = true)
    public AccessSimulationResponse simulateAccess(AccessSimulationRequest request, UserPrincipal actor) {
        EffectiveAccessAnalysisResponse current = analyzeEffectiveAccess(request.principalId(), request.tenantId(), actor);
        List<String> currentAllow = current.entries().stream()
                .filter(e -> e.decisionState() == EffectiveDecisionState.ALLOW)
                .map(EffectivePermissionEntry::permissionKey)
                .toList();

        List<String> proposedPerms = request.proposedPermissions() != null ? request.proposedPermissions() : List.of();
        List<String> newlyGranted = new ArrayList<>();
        List<String> blocked = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        for (String perm : proposedPerms) {
            if (catalogService.isProtectedPermissionKey(perm)) {
                blocked.add(perm);
                warnings.add("Protected permission cannot be simulated as granted: " + perm);
            } else if (!currentAllow.contains(perm)) {
                newlyGranted.add(perm);
            }
        }
        if (request.proposedRoles() != null && !request.proposedRoles().isEmpty()) {
            warnings.add("Proposed roles require canonical governance approval and IAM-R1..IAM-R6 closure before effective enforcement.");
        }

        List<String> proposedAllow = new ArrayList<>(currentAllow);
        proposedAllow.addAll(newlyGranted);

        return new AccessSimulationResponse(
                request.principalId(),
                currentAllow,
                proposedAllow,
                newlyGranted,
                blocked,
                warnings
        );
    }

    @Transactional(readOnly = true)
    public String exportEffectiveAccessCsv(long principalId, Long tenantId, UserPrincipal actor) {
        EffectiveAccessAnalysisResponse analysis = analyzeEffectiveAccess(principalId, tenantId, actor);
        StringBuilder sb = new StringBuilder();
        sb.append("permission_key,domain,decision_state,direct,inherited,explicit_deny,conditional,protected,explanation\n");
        for (EffectivePermissionEntry e : analysis.entries()) {
            sb.append(e.permissionKey()).append(',')
                    .append(e.domain()).append(',')
                    .append(e.decisionState().name()).append(',')
                    .append(e.direct()).append(',')
                    .append(e.inherited()).append(',')
                    .append(e.explicitDeny()).append(',')
                    .append(e.conditional()).append(',')
                    .append(e.protectedPermission()).append(',')
                    .append('"').append(e.explanation().replace("\"", "\"\"")).append('"')
                    .append('\n');
        }
        return sb.toString();
    }
}
