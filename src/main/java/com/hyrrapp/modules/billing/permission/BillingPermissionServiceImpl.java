package com.hyrrapp.modules.billing.permission;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.permission.dto.*;
import com.hyrrapp.modules.billing.permission.repository.BillingPermissionAssignmentRepository;
import com.hyrrapp.modules.billing.permission.repository.BillingPermissionAuditLogRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class BillingPermissionServiceImpl implements BillingPermissionService {

    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final BillingPermissionAssignmentRepository assignmentRepository;
    private final BillingPermissionAuditLogRepository auditLogRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;

    // Default permission set for Company Admin role
    private static final Set<BillingPermission> DEFAULT_COMPANY_ADMIN_PERMISSIONS = EnumSet.of(
            BillingPermission.BILLING_OVERVIEW_VIEW,
            BillingPermission.BILLING_PROFILE_VIEW,
            BillingPermission.BILLING_MEMBERS_VIEW,
            BillingPermission.BILLING_SUBSCRIPTION_VIEW,
            BillingPermission.BILLING_PAYMENT_HISTORY_VIEW,
            BillingPermission.BILLING_INVOICE_VIEW,
            BillingPermission.BILLING_INVOICE_DOWNLOAD,
            BillingPermission.BILLING_REFUND_VIEW,
            BillingPermission.BILLING_USAGE_VIEW,
            BillingPermission.BILLING_CONTACT_UPDATE,
            BillingPermission.BILLING_NOTIFICATION_SETTINGS_UPDATE,
            BillingPermission.BILLING_REFUND_REQUEST,
            BillingPermission.CONTRACT_VIEW,
            BillingPermission.EXCEPTION_VIEW,
            BillingPermission.EXCEPTION_MANAGE
    );

    @Override
    public List<BillingPermissionCatalogItemDto> getPermissionCatalog() {
        return Arrays.stream(BillingPermission.values())
                .map(p -> BillingPermissionCatalogItemDto.builder()
                        .permission(p.name())
                        .category(p.getCategory())
                        .description(p.getDescription())
                        .highRisk(p.isHighRisk())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public EffectiveBillingPermissionsDto getEffectivePermissions(Long companyId, Long targetUserId, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found: " + companyId));

        Long effectiveUserId = (targetUserId != null) ? targetUserId : actor.getId();

        // If inspecting another user's permissions, caller must have BILLING_PERMISSIONS_VIEW
        if (!actor.getId().equals(effectiveUserId)) {
            assertPermission(companyId, actor.getId(), BillingPermission.BILLING_PERMISSIONS_VIEW);
        } else {
            // Self inspection: ensure caller has general access to company
            billingOwnershipGuard.assertCompanyAccess(auth, companyId);
        }

        User targetUser = userRepository.findById(effectiveUserId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + effectiveUserId));

        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, effectiveUserId);
        String memberRole = memberOpt.map(m -> m.getRole().name()).orElse("NONE");
        boolean isOwner = memberOpt.map(m -> m.getRole() == CompanyRole.COMPANY_OWNER).orElse(false);
        boolean isAdmin = billingOwnershipGuard.isPlatformAdmin(targetUser);

        Set<BillingPermission> effectivePermissions = resolveEffectivePermissions(companyId, effectiveUserId);

        List<BillingPermissionAssignmentDto> activeDelegations = assignmentRepository
                .findByCompanyIdAndUserIdAndStatus(companyId, effectiveUserId, BillingPermissionAssignmentStatus.ACTIVE)
                .stream()
                .filter(a -> !a.isExpired())
                .map(this::toAssignmentDto)
                .collect(Collectors.toList());

        return EffectiveBillingPermissionsDto.builder()
                .companyId(companyId)
                .companyName(company.getName())
                .userId(targetUser.getId())
                .userEmail(targetUser.getEmail())
                .memberRole(memberRole)
                .isCompanyOwner(isOwner)
                .isPlatformAdmin(isAdmin)
                .permissions(effectivePermissions)
                .activeDelegatedAssignments(activeDelegations)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingPermissionAssignmentDto> getAssignments(Long companyId, BillingPermissionAssignmentStatus status, Long memberId, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        assertPermission(companyId, actor.getId(), BillingPermission.BILLING_PERMISSIONS_VIEW);

        List<BillingPermissionAssignmentEntity> list;
        if (memberId != null) {
            list = (status != null)
                    ? assignmentRepository.findByCompanyMemberIdAndStatus(memberId, status)
                    : assignmentRepository.findByCompanyMemberId(memberId);
        } else if (status != null) {
            list = assignmentRepository.findByCompanyIdAndStatus(companyId, status);
        } else {
            list = assignmentRepository.findByCompanyId(companyId);
        }

        return list.stream().map(this::toAssignmentDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public List<BillingPermissionAssignmentDto> grantPermissions(Long companyId, GrantBillingPermissionRequest request, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        assertPermission(companyId, actor.getId(), BillingPermission.BILLING_PERMISSIONS_MANAGE);

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found: " + companyId));

        CompanyMember targetMember = companyMemberRepository.findById(request.getCompanyMemberId())
                .orElseThrow(() -> new IllegalArgumentException("Target company member not found: " + request.getCompanyMemberId()));

        if (!companyId.equals(targetMember.getCompany().getId())) {
            throw new TenantAccessViolationException("Target member does not belong to this organization");
        }

        if (targetMember.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new TenantAccessViolationException("Cannot grant permissions to an inactive member");
        }

        // Prevent privilege self-escalation
        if (targetMember.getUser().getId().equals(actor.getId())) {
            throw new TenantAccessViolationException("Privilege escalation prevented: Administrators cannot grant delegated billing permissions to themselves");
        }

        // Enforce ownership transfer is owner-only and cannot be delegated
        if (request.getPermissions().contains(BillingPermission.BILLING_ACCOUNT_OWNERSHIP_TRANSFER)) {
            throw new TenantAccessViolationException("High-risk privilege: BILLING_ACCOUNT_OWNERSHIP_TRANSFER cannot be delegated; it is restricted to Company Owner");
        }

        // Least-privilege check: Caller cannot delegate permissions they do not possess themselves
        boolean isOwner = targetMemberBelongsToOwnerRole(companyId, actor.getId());
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);
        if (!isOwner && !isPlatformAdmin) {
            Set<BillingPermission> actorPerms = resolveEffectivePermissions(companyId, actor.getId());
            for (BillingPermission p : request.getPermissions()) {
                if (!actorPerms.contains(p)) {
                    throw new TenantAccessViolationException("Least-privilege violation: Cannot delegate permission " + p.name() + " that you do not possess");
                }
            }
        }

        List<BillingPermissionAssignmentEntity> savedEntities = new ArrayList<>();
        for (BillingPermission perm : request.getPermissions()) {
            Optional<BillingPermissionAssignmentEntity> existingOpt = assignmentRepository
                    .findByCompanyIdAndUserIdAndPermissionAndStatus(companyId, targetMember.getUser().getId(), perm, BillingPermissionAssignmentStatus.ACTIVE);

            BillingPermissionAssignmentEntity assignment;
            if (existingOpt.isPresent()) {
                assignment = existingOpt.get();
                assignment.setExpiresAt(request.getExpiresAt());
                assignment.setReason(request.getReason());
            } else {
                assignment = BillingPermissionAssignmentEntity.builder()
                        .company(company)
                        .companyMember(targetMember)
                        .user(targetMember.getUser())
                        .permission(perm)
                        .grantedByUser(actor)
                        .grantedByEmail(actor.getEmail())
                        .status(BillingPermissionAssignmentStatus.ACTIVE)
                        .expiresAt(request.getExpiresAt())
                        .reason(request.getReason())
                        .build();
            }

            assignment = assignmentRepository.save(assignment);
            savedEntities.add(assignment);

            // Record audit log
            BillingPermissionAuditLogEntity auditLog = BillingPermissionAuditLogEntity.builder()
                    .company(company)
                    .user(targetMember.getUser())
                    .companyMember(targetMember)
                    .action(BillingPermissionAuditAction.GRANTED)
                    .permission(perm)
                    .actor(actor)
                    .actorEmail(actor.getEmail())
                    .details("Granted " + perm.name() + " to " + targetMember.getUser().getEmail() + " (expires: " + request.getExpiresAt() + ")")
                    .build();
            auditLogRepository.save(auditLog);

            log.info("BILLING PERMISSION GRANTED: User {} granted {} to member {} in company #{}",
                    actor.getEmail(), perm.name(), targetMember.getUser().getEmail(), companyId);
        }

        return savedEntities.stream().map(this::toAssignmentDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void revokeAssignment(Long companyId, Long assignmentId, RevokeBillingPermissionRequest request, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        assertPermission(companyId, actor.getId(), BillingPermission.BILLING_PERMISSIONS_MANAGE);

        BillingPermissionAssignmentEntity assignment = assignmentRepository.findByIdAndCompanyId(assignmentId, companyId)
                .orElseThrow(() -> new IllegalArgumentException("Billing permission assignment not found: " + assignmentId));

        if (assignment.getStatus() != BillingPermissionAssignmentStatus.ACTIVE) {
            return;
        }

        assignment.setStatus(BillingPermissionAssignmentStatus.REVOKED);
        assignment.setRevokedAt(LocalDateTime.now());
        assignment.setRevokedByUser(actor);
        assignment.setRevocationReason(request != null ? request.getReason() : "Manual revocation by administrator");
        assignmentRepository.save(assignment);

        BillingPermissionAuditLogEntity auditLog = BillingPermissionAuditLogEntity.builder()
                .company(assignment.getCompany())
                .user(assignment.getUser())
                .companyMember(assignment.getCompanyMember())
                .action(BillingPermissionAuditAction.REVOKED)
                .permission(assignment.getPermission())
                .actor(actor)
                .actorEmail(actor.getEmail())
                .details("Revoked " + assignment.getPermission().name() + " from " + assignment.getUser().getEmail())
                .build();
        auditLogRepository.save(auditLog);

        log.info("BILLING PERMISSION REVOKED: Assignment #{} ({}) revoked by {} for company #{}",
                assignmentId, assignment.getPermission().name(), actor.getEmail(), companyId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingPermissionAuditLogDto> getAuditLogs(Long companyId, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        assertPermission(companyId, actor.getId(), BillingPermission.BILLING_AUDIT_VIEW);

        return auditLogRepository.findByCompanyIdOrderByCreatedAtDesc(companyId)
                .stream()
                .limit(100)
                .map(this::toAuditLogDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasPermission(Long companyId, Long userId, BillingPermission permission) {
        Set<BillingPermission> effective = resolveEffectivePermissions(companyId, userId);
        return effective.contains(permission);
    }

    @Override
    @Transactional(readOnly = true)
    public void assertPermission(Long companyId, Long userId, BillingPermission permission) {
        if (!hasPermission(companyId, userId, permission)) {
            // Record audit rejection event
            companyRepository.findById(companyId).ifPresent(c -> {
                userRepository.findById(userId).ifPresent(u -> {
                    BillingPermissionAuditLogEntity denialLog = BillingPermissionAuditLogEntity.builder()
                            .company(c)
                            .user(u)
                            .action(BillingPermissionAuditAction.DENIED)
                            .permission(permission)
                            .actor(u)
                            .actorEmail(u.getEmail())
                            .details("ACCESS DENIED: Missing required billing permission " + permission.name())
                            .build();
                    auditLogRepository.save(denialLog);
                });
            });

            log.warn("BILLING ACCESS DENIED: User #{} missing permission {} for company #{}", userId, permission.name(), companyId);
            throw new TenantAccessViolationException("Access denied: Missing required billing permission " + permission.name());
        }
    }

    @Override
    @Transactional
    public void invalidateMemberBillingPermissions(Long companyId, Long companyMemberId, String reason) {
        List<BillingPermissionAssignmentEntity> activeList = assignmentRepository
                .findByCompanyMemberIdAndStatus(companyMemberId, BillingPermissionAssignmentStatus.ACTIVE);

        for (BillingPermissionAssignmentEntity a : activeList) {
            a.setStatus(BillingPermissionAssignmentStatus.REVOKED);
            a.setRevokedAt(LocalDateTime.now());
            a.setRevocationReason("Membership invalidated: " + reason);
            assignmentRepository.save(a);

            BillingPermissionAuditLogEntity logEntity = BillingPermissionAuditLogEntity.builder()
                    .company(a.getCompany())
                    .user(a.getUser())
                    .companyMember(a.getCompanyMember())
                    .action(BillingPermissionAuditAction.REVOKED)
                    .permission(a.getPermission())
                    .actor(null)
                    .actorEmail("SYSTEM_OFFBOARDING")
                    .details("Permission automatically revoked due to membership termination")
                    .build();
            auditLogRepository.save(logEntity);
        }
        log.info("INVALIDATED BILLING PERMISSIONS: Member #{} permissions revoked for company #{}", companyMemberId, companyId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SuperAdminBillingDelegateDto> getSuperAdminDelegatesDirectory(String search, Boolean hasHighRisk, Pageable pageable) {
        Page<Company> companies = companyRepository.findAll(pageable);
        List<SuperAdminBillingDelegateDto> items = new ArrayList<>();

        for (Company comp : companies.getContent()) {
            List<BillingPermissionAssignmentEntity> active = assignmentRepository
                    .findByCompanyIdAndStatus(comp.getId(), BillingPermissionAssignmentStatus.ACTIVE);

            // Group by user
            Map<Long, List<BillingPermissionAssignmentEntity>> userMap = active.stream()
                    .collect(Collectors.groupingBy(a -> a.getUser().getId()));

            for (Map.Entry<Long, List<BillingPermissionAssignmentEntity>> entry : userMap.entrySet()) {
                Long uid = entry.getKey();
                User u = entry.getValue().get(0).getUser();
                CompanyMember m = entry.getValue().get(0).getCompanyMember();

                if (search != null && !search.isBlank()) {
                    String q = search.toLowerCase();
                    boolean matches = (u.getEmail() != null && u.getEmail().toLowerCase().contains(q))
                            || (comp.getName() != null && comp.getName().toLowerCase().contains(q));
                    if (!matches) continue;
                }

                Set<BillingPermission> perms = entry.getValue().stream()
                        .filter(a -> !a.isExpired())
                        .map(BillingPermissionAssignmentEntity::getPermission)
                        .collect(Collectors.toSet());

                boolean highRisk = perms.stream().anyMatch(BillingPermission::isHighRisk);
                if (hasHighRisk != null && hasHighRisk && !highRisk) {
                    continue;
                }

                items.add(SuperAdminBillingDelegateDto.builder()
                        .companyId(comp.getId())
                        .companyName(comp.getName())
                        .userId(uid)
                        .userEmail(u.getEmail())
                        .memberRole(m != null && m.getRole() != null ? m.getRole().name() : "MEMBER")
                        .permissions(perms)
                        .totalActivePermissions(perms.size())
                        .hasHighRiskPermissions(highRisk)
                        .build());
            }
        }

        return new PageImpl<>(items, pageable, companies.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Set<BillingPermission> resolveEffectivePermissions(Long companyId, Long userId) {
        // Platform Admin has all permissions
        User user = userRepository.findById(userId).orElse(null);
        if (user != null && billingOwnershipGuard.isPlatformAdmin(user)) {
            return EnumSet.allOf(BillingPermission.class);
        }

        // Active company membership check
        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, userId);
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            return Collections.emptySet(); // Inactive or non-members have zero permissions
        }

        CompanyMember member = memberOpt.get();
        Set<BillingPermission> permissions = EnumSet.noneOf(BillingPermission.class);

        // 1. Role-based default permissions
        if (member.getRole() == CompanyRole.COMPANY_OWNER) {
            return EnumSet.allOf(BillingPermission.class);
        } else if (member.getRole() == CompanyRole.COMPANY_ADMIN) {
            permissions.addAll(DEFAULT_COMPANY_ADMIN_PERMISSIONS);
        }

        // 2. Add active, non-expired delegated assignments
        List<BillingPermissionAssignmentEntity> assignments = assignmentRepository
                .findByCompanyIdAndUserIdAndStatus(companyId, userId, BillingPermissionAssignmentStatus.ACTIVE);

        LocalDateTime now = LocalDateTime.now();
        for (BillingPermissionAssignmentEntity a : assignments) {
            if (a.getExpiresAt() == null || a.getExpiresAt().isAfter(now)) {
                permissions.add(a.getPermission());
            }
        }

        return Collections.unmodifiableSet(permissions);
    }

    private boolean targetMemberBelongsToOwnerRole(Long companyId, Long userId) {
        return companyMemberRepository.findByCompanyIdAndUserId(companyId, userId)
                .map(m -> m.getRole() == CompanyRole.COMPANY_OWNER)
                .orElse(false);
    }

    private BillingPermissionAssignmentDto toAssignmentDto(BillingPermissionAssignmentEntity entity) {
        String memberName = "Unknown";
        String memberEmail = "";
        String memberRole = "";

        if (entity.getCompanyMember() != null) {
            memberRole = entity.getCompanyMember().getRole() != null ? entity.getCompanyMember().getRole().name() : "";
            if (entity.getCompanyMember().getUser() != null) {
                User u = entity.getCompanyMember().getUser();
                memberName = (u.getFirstName() != null ? u.getFirstName() + " " + (u.getLastName() != null ? u.getLastName() : "") : u.getEmail()).trim();
                memberEmail = u.getEmail();
            }
        } else if (entity.getUser() != null) {
            User u = entity.getUser();
            memberName = (u.getFirstName() != null ? u.getFirstName() + " " + (u.getLastName() != null ? u.getLastName() : "") : u.getEmail()).trim();
            memberEmail = u.getEmail();
        }

        BillingPermission p = entity.getPermission();

        return BillingPermissionAssignmentDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompany() != null ? entity.getCompany().getId() : null)
                .companyMemberId(entity.getCompanyMember() != null ? entity.getCompanyMember().getId() : null)
                .userId(entity.getUser() != null ? entity.getUser().getId() : null)
                .memberName(memberName)
                .memberEmail(memberEmail)
                .memberRole(memberRole)
                .permission(p)
                .category(p != null ? p.getCategory() : "")
                .description(p != null ? p.getDescription() : "")
                .highRisk(p != null && p.isHighRisk())
                .status(entity.getStatus())
                .grantedByEmail(entity.getGrantedByEmail())
                .expiresAt(entity.getExpiresAt())
                .isExpired(entity.isExpired())
                .reason(entity.getReason())
                .createdAt(entity.getCreatedAt())
                .revokedAt(entity.getRevokedAt())
                .revocationReason(entity.getRevocationReason())
                .build();
    }

    private BillingPermissionAuditLogDto toAuditLogDto(BillingPermissionAuditLogEntity entity) {
        return BillingPermissionAuditLogDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompany() != null ? entity.getCompany().getId() : null)
                .userId(entity.getUser() != null ? entity.getUser().getId() : null)
                .userEmail(entity.getUser() != null ? entity.getUser().getEmail() : "")
                .action(entity.getAction() != null ? entity.getAction().name() : "")
                .permission(entity.getPermission() != null ? entity.getPermission().name() : "")
                .actorEmail(entity.getActorEmail())
                .details(entity.getDetails())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
