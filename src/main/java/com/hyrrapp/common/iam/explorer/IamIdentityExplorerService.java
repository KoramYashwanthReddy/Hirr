package com.hyrrapp.common.iam.explorer;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.contract.accessassignment.RoleAssignmentEntity;
import com.hyrrapp.common.contract.accessassignment.RoleAssignmentRepository;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.common.iam.matrix.IamRoleHierarchyExplorerService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

import static com.hyrrapp.common.iam.explorer.IamExplorerModels.*;

@Service
@RequiredArgsConstructor
public class IamIdentityExplorerService {

    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final RoleAssignmentRepository roleAssignmentRepository;
    private final IamAdminSecurityService securityService;
    private final IamRoleHierarchyExplorerService hierarchyService;
    private final IamM53AssignmentRequestRepository assignmentRequestRepository;
    private final IamM53AuditHistoryRepository auditHistoryRepository;
    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public PageResponse<IdentitySummary> listIdentities(
            Long tenantId,
            String search,
            IdentityClassification classification,
            Boolean activeOnly,
            int page,
            int size,
            UserPrincipal actor
    ) {
        securityService.requireReadAccess(tenantId, actor);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));

        List<User> candidates;
        if (tenantId != null) {
            List<Long> memberUserIds = companyMemberRepository.findByCompanyId(tenantId).stream()
                    .map(m -> m.getUser().getId())
                    .distinct()
                    .toList();
            candidates = memberUserIds.isEmpty() ? List.of() : userRepository.findAllById(memberUserIds);
        } else {
            candidates = userRepository.findAll();
        }

        String needle = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<IdentitySummary> filtered = candidates.stream()
                .filter(u -> activeOnly == null || !activeOnly || (u.isActive() && !u.isDeleted()))
                .map(this::toSummary)
                .filter(s -> classification == null || s.classification() == classification)
                .filter(s -> needle.isEmpty()
                        || s.displayName().toLowerCase(Locale.ROOT).contains(needle)
                        || s.maskedEmail().toLowerCase(Locale.ROOT).contains(needle)
                        || s.primaryRole().toLowerCase(Locale.ROOT).contains(needle)
                        || String.valueOf(s.principalId()).equals(needle))
                .sorted(Comparator.comparing(IdentitySummary::principalId))
                .toList();

        int from = Math.min(safePage * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());
        int totalPages = (int) Math.ceil((double) filtered.size() / safeSize);

        return PageResponse.<IdentitySummary>builder()
                .content(filtered.subList(from, to))
                .page(safePage)
                .size(safeSize)
                .totalElements(filtered.size())
                .totalPages(totalPages)
                .first(safePage == 0)
                .last(safePage + 1 >= totalPages)
                .build();
    }

    @Transactional(readOnly = true)
    public IdentityAccessDetail getIdentityDetail(long principalId, Long tenantId, UserPrincipal actor) {
        securityService.requireReadAccess(tenantId, actor);
        User user = userRepository.findById(principalId)
                .orElseThrow(() -> new BadRequestException("Identity not found: " + principalId));

        if (tenantId != null && companyMemberRepository.findByCompanyIdAndUserId(tenantId, principalId).isEmpty()) {
            throw new AccessDeniedException("Identity does not belong to the requested tenant");
        }

        List<CompanyMembershipSummary> memberships = loadMemberships(principalId, tenantId);
        List<RoleAssignmentDetail> assignments = loadRoleAssignments(principalId, tenantId);
        List<TemporalOrPamSummary> temporalAndPam = loadTemporalAndPam(principalId);
        long openSod = safeCount("SELECT COUNT(*) FROM iam_sod_conflicts WHERE principal_id = ? AND status IN ('OPEN', 'UNDER_INVESTIGATION')", principalId);
        long openRisk = safeCount("SELECT COUNT(*) FROM iam_access_risk_findings WHERE principal_id = ? AND status IN ('OPEN', 'ACKNOWLEDGED', 'IN_REMEDIATION')", principalId);

        List<AssignmentRequestResponse> pendingReqs = assignmentRequestRepository
                .findTop15ByTargetPrincipalIdOrderByRequestedAtDescIdDesc(principalId)
                .stream()
                .filter(r -> tenantId == null || Objects.equals(tenantId, r.getTenantId()))
                .map(IamAccessAssignmentGovernanceService::toResponse)
                .toList();

        List<IdentityAuditItem> history = auditHistoryRepository
                .findTop20ByTargetIdOrderByOccurredAtDescIdDesc(String.valueOf(principalId))
                .stream()
                .map(a -> new IdentityAuditItem(
                        a.getEventCode(),
                        securityService.maskActorId(a.getActorId()),
                        a.getActorRole(),
                        a.getActionType(),
                        a.getTargetId(),
                        a.getOutcome(),
                        a.getReason(),
                        a.getOccurredAt()
                ))
                .toList();

        return new IdentityAccessDetail(
                toSummary(user),
                user.getWorkLocation(),
                user.getTimezone(),
                memberships,
                assignments,
                temporalAndPam,
                openSod,
                openRisk,
                pendingReqs,
                history
        );
    }

    @Transactional(readOnly = true)
    public IdentityComparisonResponse compareIdentities(
            long leftPrincipalId,
            long rightPrincipalId,
            Long tenantId,
            UserPrincipal actor
    ) {
        IdentityAccessDetail left = getIdentityDetail(leftPrincipalId, tenantId, actor);
        IdentityAccessDetail right = getIdentityDetail(rightPrincipalId, tenantId, actor);

        Set<String> leftRoles = new TreeSet<>();
        leftRoles.add("CORE_SYSTEM:" + left.summary().primaryRole());
        left.roleAssignments().forEach(r -> leftRoles.add(r.canonicalRole()));

        Set<String> rightRoles = new TreeSet<>();
        rightRoles.add("CORE_SYSTEM:" + right.summary().primaryRole());
        right.roleAssignments().forEach(r -> rightRoles.add(r.canonicalRole()));

        List<String> sharedRoles = leftRoles.stream().filter(rightRoles::contains).toList();
        List<String> onlyLeftRoles = leftRoles.stream().filter(r -> !rightRoles.contains(r)).toList();
        List<String> onlyRightRoles = rightRoles.stream().filter(r -> !leftRoles.contains(r)).toList();

        return new IdentityComparisonResponse(
                leftPrincipalId,
                rightPrincipalId,
                sharedRoles,
                onlyLeftRoles,
                onlyRightRoles,
                List.of(),
                List.of(),
                List.of()
        );
    }

    private IdentitySummary toSummary(User user) {
        Role role = user.getRole() != null ? user.getRole() : Role.USER;
        IdentityClassification cls = classify(role);
        String displayName = user.getName() != null && !user.getName().isBlank()
                ? user.getName()
                : ((user.getFirstName() != null ? user.getFirstName() : "") + " " + (user.getLastName() != null ? user.getLastName() : "")).trim();
        if (displayName.isBlank()) {
            displayName = securityService.maskActorId(user.getId());
        }

        long activeRoles = 0L;
        try {
            activeRoles = roleAssignmentRepository.findByPrincipalIdOrderByIdAsc(user.getId()).stream()
                    .filter(r -> r.getStatus() != null && "ACTIVE".equals(r.getStatus().name()))
                    .count();
        } catch (Exception ignored) {
            activeRoles = 0L;
        }
        long memberships = safeCount("SELECT COUNT(*) FROM company_members WHERE user_id = ?", user.getId());
        long risks = safeCount("SELECT COUNT(*) FROM iam_access_risk_findings WHERE principal_id = ? AND status IN ('OPEN', 'ACKNOWLEDGED', 'IN_REMEDIATION')", user.getId());

        return new IdentitySummary(
                user.getId(),
                displayName,
                securityService.maskEmail(user.getEmail()),
                role.name(),
                cls,
                user.isActive(),
                user.isDeleted(),
                user.getDepartment(),
                user.getTitle(),
                activeRoles,
                memberships,
                risks
        );
    }

    private IdentityClassification classify(Role role) {
        if (IamAdminSecurityService.READ_ROLES.contains(role)) {
            return IdentityClassification.ADMINISTRATIVE;
        }
        return IdentityClassification.HUMAN;
    }

    private List<CompanyMembershipSummary> loadMemberships(long principalId, Long tenantId) {
        try {
            List<CompanyMember> list = companyMemberRepository.findByUserId(principalId);
            return list.stream()
                    .filter(m -> tenantId == null || (m.getCompany() != null && Objects.equals(tenantId, m.getCompany().getId())))
                    .map(m -> new CompanyMembershipSummary(
                            m.getCompany() != null ? m.getCompany().getId() : null,
                            m.getCompany() != null ? m.getCompany().getName() : "UNKNOWN",
                            m.getRole() != null ? m.getRole().name() : "UNKNOWN",
                            m.getStatus() != null ? m.getStatus().name() : "UNKNOWN"
                    ))
                    .toList();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<RoleAssignmentDetail> loadRoleAssignments(long principalId, Long tenantId) {
        List<RoleAssignmentDetail> details = new ArrayList<>();
        try {
            List<RoleAssignmentEntity> direct = roleAssignmentRepository.findByPrincipalIdOrderByIdAsc(principalId);
            Map<String, List<String>> parentMap = hierarchyService.loadParentMap(tenantId);
            for (RoleAssignmentEntity e : direct) {
                if (tenantId != null && !Objects.equals(tenantId, e.getTenantId())) {
                    continue;
                }
                details.add(new RoleAssignmentDetail(
                        e.getId(),
                        e.getCanonicalRole(),
                        e.getScopeType() != null ? e.getScopeType().name() : "PLATFORM",
                        e.getTenantId(),
                        e.getStatus() != null ? e.getStatus().name() : "UNKNOWN",
                        e.getSource() != null ? e.getSource().name() : "CANONICAL",
                        false,
                        null,
                        e.getEffectiveAt()
                ));
                for (String anc : hierarchyService.collectAncestors(e.getCanonicalRole(), parentMap)) {
                    details.add(new RoleAssignmentDetail(
                            null,
                            anc,
                            e.getScopeType() != null ? e.getScopeType().name() : "PLATFORM",
                            e.getTenantId(),
                            e.getStatus() != null ? e.getStatus().name() : "UNKNOWN",
                            "HIERARCHY_INHERITANCE",
                            true,
                            e.getCanonicalRole(),
                            e.getEffectiveAt()
                    ));
                }
            }
        } catch (Exception ignored) {
            // Empty in slice tests
        }
        return details;
    }

    private List<TemporalOrPamSummary> loadTemporalAndPam(long principalId) {
        List<TemporalOrPamSummary> list = new ArrayList<>();
        try {
            List<Map<String, Object>> tempRows = jdbcTemplate.queryForList(
                    "SELECT request_code, target_role, status, expires_at FROM iam_temporal_access_requests WHERE principal_id = ? ORDER BY id DESC LIMIT 10",
                    principalId
            );
            for (Map<String, Object> r : tempRows) {
                list.add(new TemporalOrPamSummary(
                        "TEMPORAL",
                        String.valueOf(r.get("request_code")),
                        String.valueOf(r.get("target_role")),
                        String.valueOf(r.get("status")),
                        toInstant(r.get("expires_at"))
                ));
            }
        } catch (Exception ignored) {
            // Ignore
        }
        try {
            List<Map<String, Object>> pamRows = jdbcTemplate.queryForList(
                    "SELECT session_code, target_role, status, expires_at FROM iam_privileged_sessions WHERE principal_id = ? ORDER BY id DESC LIMIT 10",
                    principalId
            );
            for (Map<String, Object> r : pamRows) {
                list.add(new TemporalOrPamSummary(
                        "PAM_SESSION",
                        String.valueOf(r.get("session_code")),
                        String.valueOf(r.get("target_role")),
                        String.valueOf(r.get("status")),
                        toInstant(r.get("expires_at"))
                ));
            }
        } catch (Exception ignored) {
            // Ignore
        }
        return list;
    }

    private long safeCount(String sql, Object... args) {
        try {
            Long val = jdbcTemplate.queryForObject(sql, Long.class, args);
            return val != null ? val : 0L;
        } catch (Exception ex) {
            return 0L;
        }
    }

    private Instant toInstant(Object val) {
        if (val instanceof Timestamp ts) return ts.toInstant();
        if (val instanceof Instant inst) return inst;
        return null;
    }
}
