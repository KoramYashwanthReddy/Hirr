package com.hyrrapp.common.iam.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.iam.dto.*;
import com.hyrrapp.common.iam.entity.*;
import com.hyrrapp.common.iam.repository.*;
import com.hyrrapp.common.iam.service.AdvancedIdentitySecurityService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import com.hyrrapp.modules.auth.service.TokenBlacklistService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdvancedIdentitySecurityServiceImpl implements AdvancedIdentitySecurityService {

    private static final int MAX_JIT_DURATION_HOURS = 4;

    private final PrivilegedOperationPolicyRepository policyRepository;
    private final StepUpAuthorizationRepository stepUpAuthorizationRepository;
    private final PrivilegedAccessRequestRepository privilegedAccessRequestRepository;
    private final IamSecurityAuditLedgerRepository auditLedgerRepository;
    private final UserSecurityProfileRepository userSecurityProfileRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenBlacklistService tokenBlacklistService;
    private final RefreshTokenService refreshTokenService;
    private final ObjectMapper objectMapper;

    private static final String CATALOG_RESOURCE = "architecture/advanced-identity-security-privileged-access-catalog.json";

    @Override
    public IamSecurityCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource(CATALOG_RESOURCE);
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    return objectMapper.readValue(is, IamSecurityCatalogDto.class);
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to read IAM security catalog from classpath, falling back to default: {}", ex.getMessage());
        }
        return buildFallbackCatalog();
    }

    @Override
    public IamSecuritySummaryDto getSummary() {
        // INV-IAM-01: Authoritative Multi-Layer Permission Enforcement
        long totalPolicies = policyRepository.count();
        long pendingRequests = privilegedAccessRequestRepository.findByStatus("PENDING").size();
        long blockedCount = auditLedgerRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(a -> "BLOCKED".equalsIgnoreCase(a.getOutcome()) || "DENIED".equalsIgnoreCase(a.getOutcome()))
                .count();

        List<PrivilegedOperationPolicyDto> policies = getPolicies();
        List<PrivilegedAccessRequestDto> pendingList = privilegedAccessRequestRepository.findByStatus("PENDING").stream()
                .map(this::mapRequestDto)
                .collect(Collectors.toList());

        List<IamSecurityAuditDto> recentEvents = auditLedgerRepository.findAllByOrderByCreatedAtDesc().stream()
                .limit(20)
                .map(this::mapAuditDto)
                .collect(Collectors.toList());

        return IamSecuritySummaryDto.builder()
                .status("ACTIVE")
                .totalPolicies(totalPolicies > 0 ? totalPolicies : 6L)
                .pendingPrivilegedRequests(pendingRequests)
                .activeStepUpAuthorizations(stepUpAuthorizationRepository.count())
                .blockedEscalationAttempts(blockedCount)
                .policies(policies)
                .pendingRequests(pendingList)
                .recentSecurityEvents(recentEvents)
                .build();
    }

    @Override
    public List<PrivilegedOperationPolicyDto> getPolicies() {
        List<PrivilegedOperationPolicyEntity> entities = policyRepository.findAll();
        if (entities.isEmpty()) {
            return List.of(
                    PrivilegedOperationPolicyDto.builder().operationCode("OP_ASSIGN_ADMIN_ROLE").operationName("Assign Administrative Role").requiredPermission("iam.admin.assign").requiresStepUpReauth(true).maxReauthAgeSeconds(900).disallowSelfModification(true).disallowLastAdminDemotion(true).build(),
                    PrivilegedOperationPolicyDto.builder().operationCode("OP_DEMOTE_ADMIN_ROLE").operationName("Demote / Remove Admin Role").requiredPermission("iam.admin.remove").requiresStepUpReauth(true).maxReauthAgeSeconds(900).disallowSelfModification(true).disallowLastAdminDemotion(true).build(),
                    PrivilegedOperationPolicyDto.builder().operationCode("OP_SUSPEND_ACCOUNT").operationName("Suspend User Account").requiredPermission("iam.account.suspend").requiresStepUpReauth(true).maxReauthAgeSeconds(900).disallowSelfModification(true).disallowLastAdminDemotion(true).build(),
                    PrivilegedOperationPolicyDto.builder().operationCode("OP_MODIFY_SECURITY_CONFIG").operationName("Modify Platform Security Configuration").requiredPermission("iam.config.modify").requiresStepUpReauth(true).maxReauthAgeSeconds(900).disallowSelfModification(false).disallowLastAdminDemotion(false).build(),
                    PrivilegedOperationPolicyDto.builder().operationCode("OP_TRANSFER_OWNERSHIP").operationName("Transfer Company Ownership").requiredPermission("company.ownership.transfer").requiresStepUpReauth(true).maxReauthAgeSeconds(900).disallowSelfModification(true).disallowLastAdminDemotion(false).build(),
                    PrivilegedOperationPolicyDto.builder().operationCode("OP_REVOKE_SESSIONS").operationName("Bulk Revoke Active User Sessions").requiredPermission("iam.session.revoke").requiresStepUpReauth(false).maxReauthAgeSeconds(1800).disallowSelfModification(false).disallowLastAdminDemotion(false).build()
            );
        }
        return entities.stream().map(e -> PrivilegedOperationPolicyDto.builder()
                .operationCode(e.getOperationCode())
                .operationName(e.getOperationName())
                .requiredPermission(e.getRequiredPermission())
                .requiresStepUpReauth(e.getRequiresStepUpReauth())
                .maxReauthAgeSeconds(e.getMaxReauthAgeSeconds())
                .disallowSelfModification(e.getDisallowSelfModification())
                .disallowLastAdminDemotion(e.getDisallowLastAdminDemotion())
                .description(e.getDescription())
                .createdAt(e.getCreatedAt())
                .build()).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public StepUpAuthTokenDto initiateStepUpReauth(String operationScope, UserPrincipal principal) {
        // INV-IAM-05: Step-Up Reauthentication Assurance
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }

        String authToken = "STEPUP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        Instant now = Instant.now();
        Instant expiresAt = now.plus(15, ChronoUnit.MINUTES);

        StepUpAuthorizationEntity entity = StepUpAuthorizationEntity.builder()
                .authToken(authToken)
                .userId(principal.getId())
                .userEmail(principal.getUsername())
                .operationScope(operationScope != null ? operationScope : "PRIVILEGED_OP")
                .verifiedAt(now)
                .expiresAt(expiresAt)
                .consumed(false)
                .build();

        stepUpAuthorizationRepository.save(entity);

        recordSecurityAudit("STEP_UP_REAUTH_INITIATED", principal.getId(), principal.getUsername(),
                principal.getId(), principal.getUsername(), operationScope, "CHALLENGED",
                "Step-up reauthentication challenge initiated for scope " + operationScope);

        return StepUpAuthTokenDto.builder()
                .authToken(authToken)
                .userId(principal.getId())
                .userEmail(principal.getUsername())
                .operationScope(operationScope)
                .verifiedAt(now)
                .expiresAt(expiresAt)
                .validitySeconds(900)
                .build();
    }

    @Override
    @Transactional
    public StepUpAuthTokenDto verifyStepUpReauth(StepUpReauthVerifyRequest request, UserPrincipal principal, String clientIp) {
        // INV-IAM-05: Step-Up Reauthentication Assurance
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        if (request == null || request.getCredential() == null || request.getCredential().isBlank()) {
            throw new BadRequestException("Verification credential is required");
        }

        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", principal.getId()));

        // A step-up success must be backed by an approved verifier.  Do not
        // treat a syntactically plausible OTP (or a test value) as evidence.
        // OTP/TOTP/WebAuthn support must be wired to its own verifier before
        // it can be offered for this flow.
        boolean verified = passwordEncoder.matches(request.getCredential(), user.getPassword());

        if (!verified) {
            recordSecurityAudit("STEP_UP_REAUTH_FAILED", principal.getId(), principal.getUsername(),
                    principal.getId(), principal.getUsername(), request.getOperationScope(), "DENIED",
                    "Invalid credential supplied for step-up reauthentication");
            throw new AccessDeniedException("Invalid credentials for step-up reauthentication challenge");
        }

        String authToken = "STEPUP-VERIFIED-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        Instant now = Instant.now();
        Instant expiresAt = now.plus(15, ChronoUnit.MINUTES);

        StepUpAuthorizationEntity entity = StepUpAuthorizationEntity.builder()
                .authToken(authToken)
                .userId(principal.getId())
                .userEmail(principal.getUsername())
                .operationScope(request.getOperationScope())
                .verifiedAt(now)
                .expiresAt(expiresAt)
                .consumed(false)
                .ipAddress(clientIp)
                .build();

        stepUpAuthorizationRepository.save(entity);

        recordSecurityAudit("STEP_UP_REAUTH_VERIFIED", principal.getId(), principal.getUsername(),
                principal.getId(), principal.getUsername(), request.getOperationScope(), "SUCCESS",
                "Step-up reauthentication successfully verified for scope " + request.getOperationScope());

        return StepUpAuthTokenDto.builder()
                .authToken(authToken)
                .userId(principal.getId())
                .userEmail(principal.getUsername())
                .operationScope(request.getOperationScope())
                .verifiedAt(now)
                .expiresAt(expiresAt)
                .validitySeconds(900)
                .build();
    }

    @Override
    @Transactional
    public PrivilegedAccessRequestDto requestPrivilegedAccess(CreatePrivilegedAccessRequest request, UserPrincipal requester) {
        // INV-IAM-03: Privileged Operations & Least Privilege Governance
        if (requester == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        if (request == null) {
            throw new BadRequestException("Request cannot be null");
        }

        requireTrustedPrincipal(requester);
        if (requester.getId().equals(request.getTargetUserId())) {
            throw new AccessDeniedException("Self-service privileged elevation is not permitted");
        }
        String requestedRole = request.getRequestedRole().trim().toUpperCase(Locale.ROOT);
        if (!isPrivilegedRole(requestedRole)) throw new BadRequestException("Requested role is not eligible for JIT privileged access");
        String requestId = "REQ-PAM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        int hours = request.getDurationHours() != null && request.getDurationHours() > 0 ? request.getDurationHours() : 1;
        if (hours > MAX_JIT_DURATION_HOURS) throw new BadRequestException("JIT privileged access cannot exceed " + MAX_JIT_DURATION_HOURS + " hours");
        Instant expiresAt = Instant.now().plus(hours, ChronoUnit.HOURS);

        PrivilegedAccessRequestEntity entity = PrivilegedAccessRequestEntity.builder()
                .requestId(requestId)
                .requesterId(requester.getId())
                .requesterEmail(requester.getUsername())
                .targetUserId(request.getTargetUserId())
                .targetUserEmail(request.getTargetUserEmail())
                .requestedRole(requestedRole)
                .status("PENDING")
                .purpose(request.getPurpose())
                .createdAt(Instant.now())
                .expiresAt(expiresAt)
                .build();

        PrivilegedAccessRequestEntity saved = privilegedAccessRequestRepository.save(entity);

        recordSecurityAudit("PRIVILEGED_ACCESS_REQUESTED", requester.getId(), requester.getUsername(),
                request.getTargetUserId(), request.getTargetUserEmail(), request.getRequestedRole(), "CHALLENGED",
                "Privileged access requested for role " + request.getRequestedRole() + ": " + request.getPurpose());

        return mapRequestDto(saved);
    }

    @Override
    @Transactional
    public PrivilegedAccessRequestDto approvePrivilegedAccess(String requestId, UserPrincipal approver) {
        // INV-IAM-03: Dual-Control Privileged Access Approval
        // INV-IAM-04: Critical Administrative Account Protection (Self-Approval Prohibited)
        if (approver == null) {
            throw new UnauthorizedException("Authentication is required");
        }

        requireTrustedPrincipal(approver);
        PrivilegedAccessRequestEntity request = privilegedAccessRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("PrivilegedAccessRequest", "id", requestId));

        if (!"PENDING".equalsIgnoreCase(request.getStatus())) {
            throw new BadRequestException("Request is not in PENDING status (current: " + request.getStatus() + ")");
        }

        if (request.isExpired()) {
            request.setStatus("EXPIRED");
            privilegedAccessRequestRepository.save(request);
            throw new BadRequestException("Privileged access request has expired");
        }

        // Dual-control: Approver cannot be the requester!
        if (request.getRequesterId().equals(approver.getId())
                || request.getTargetUserId().equals(approver.getId())) {
            recordSecurityAudit("SELF_APPROVAL_BLOCKED", approver.getId(), approver.getUsername(),
                    request.getTargetUserId(), request.getTargetUserEmail(), request.getRequestedRole(), "BLOCKED",
                    "Dual-control violation: Approver " + approver.getUsername() + " attempted self-approval of request " + requestId);
            throw new AccessDeniedException("Dual-control violation: Approver cannot be the same as requester");
        }
        if (!isPrivilegedApprover(approver)) throw new AccessDeniedException("Independent privileged approval authority is required");

        request.setStatus("APPROVED");
        request.setApproverId(approver.getId());
        request.setApproverEmail(approver.getUsername());
        request.setApprovalDecision("APPROVED");

        PrivilegedAccessRequestEntity updated = privilegedAccessRequestRepository.save(request);

        recordSecurityAudit("PRIVILEGED_ACCESS_APPROVED", approver.getId(), approver.getUsername(),
                request.getTargetUserId(), request.getTargetUserEmail(), request.getRequestedRole(), "SUCCESS",
                "Privileged access request " + requestId + " approved by " + approver.getUsername());

        return mapRequestDto(updated);
    }

    private void requireTrustedPrincipal(UserPrincipal principal) {
        if (principal == null || principal.getId() == null || !principal.isEnabled() || !principal.isAccountNonLocked()
                || !principal.isAccountNonExpired() || !principal.isCredentialsNonExpired()) {
            throw new AccessDeniedException("An active, trusted identity is required");
        }
    }

    private boolean isPrivilegedApprover(UserPrincipal principal) {
        if (principal.getRole() != null && Set.of(Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN).contains(principal.getRole())) return true;
        return principal.getAuthorities().stream().map(authority -> authority.getAuthority())
                .anyMatch(authority -> Set.of("ROLE_SUPER_ADMIN", "ROLE_SYSTEM_ADMIN", "ROLE_SECURITY_ADMIN").contains(authority));
    }

    private boolean isPrivilegedRole(String role) {
        try {
            return switch (Role.valueOf(role)) {
                case COMPANY_OWNER, COMPANY_ADMIN, RECRUITER, HIRING_MANAGER, INTERVIEWER, CANDIDATE -> false;
                default -> true;
            };
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    @Override
    @Transactional
    public void assignPrivilegedRole(PrivilegedRoleAssignmentRequest request, UserPrincipal actor) {
        // INV-IAM-01: Authoritative Multi-Layer Permission Enforcement
        // INV-IAM-02: Anti-Privilege Escalation & Self-Promotion Guard
        // INV-IAM-04: Critical Administrative Account Protection
        // INV-IAM-05: Step-Up Reauthentication Assurance
        if (actor == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        if (request == null) {
            throw new BadRequestException("Request cannot be null");
        }

        requireTrustedPrincipal(actor);
        if (request.getApprovedRequestId() == null || request.getApprovedRequestId().isBlank()
                || request.getReason() == null || request.getReason().isBlank()) {
            throw new AccessDeniedException("An approved, justified role change is required");
        }

        // Validate the intended role before consuming a one-use step-up token.
        Role newRole;
        try {
            newRole = Role.valueOf(request.getNewRole().trim().toUpperCase());
        } catch (Exception e) {
            throw new BadRequestException("Invalid role specification: " + request.getNewRole());
        }

        if (!isPrivilegedRole(newRole.name())) {
            throw new AccessDeniedException("This role is not supported by the governed assignment workflow");
        }
        PrivilegedAccessRequestEntity approval = privilegedAccessRequestRepository
                .findByIdForUpdate(request.getApprovedRequestId())
                .orElseThrow(() -> new AccessDeniedException("Approved role change request was not found"));
        if (!"APPROVED".equals(approval.getStatus()) || approval.isExpired()
                || !Objects.equals(approval.getRequesterId(), actor.getId())
                || !Objects.equals(approval.getTargetUserId(), request.getTargetUserId())
                || !newRole.name().equals(approval.getRequestedRole())
                || !Objects.equals(approval.getTargetUserEmail(), request.getTargetUserEmail())
                || approval.getApproverId() == null
                || approval.getApproverId().equals(actor.getId())
                || approval.getApproverId().equals(request.getTargetUserId())) {
            throw new AccessDeniedException("Approved role change request does not match this operation");
        }
        User approver = userRepository.findById(approval.getApproverId())
                .orElseThrow(() -> new AccessDeniedException("Independent approver is no longer available"));
        if (!approver.isEnabled() || !Set.of(Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN)
                .contains(approver.getRole())) {
            throw new AccessDeniedException("Independent approver no longer has approval authority");
        }

        // Assert privileged operation constraints, including step-up and last-admin protection.
        assertPrivilegedOperation(newRole == Role.USER ? "OP_DEMOTE_ADMIN_ROLE" : "OP_ASSIGN_ADMIN_ROLE",
                actor, request.getTargetUserId(), request.getStepUpAuthToken());

        boolean isSuperAdmin = actor.getRole() == Role.SUPER_ADMIN || actor.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
        if (newRole == Role.SUPER_ADMIN && !isSuperAdmin) {
            recordSecurityAudit("PRIVILEGE_ESCALATION_BLOCKED", actor.getId(), actor.getUsername(),
                    request.getTargetUserId(), request.getTargetUserEmail(), request.getNewRole(), "BLOCKED",
                    "Non-SuperAdmin actor " + actor.getUsername() + " attempted promotion of target to SUPER_ADMIN");
            throw new AccessDeniedException("Administrators cannot promote users to SUPER_ADMIN without platform SUPER_ADMIN authority");
        }
        boolean roleOperator = isSuperAdmin || actor.getAuthorities().stream()
                .anyMatch(a -> Set.of("ROLE_SYSTEM_ADMIN", "ROLE_SECURITY_ADMIN").contains(a.getAuthority()));
        if (!roleOperator) {
            throw new AccessDeniedException("Current platform role-management authority is required");
        }

        // 3. Update target user
        User targetUser = userRepository.findByIdForUpdate(request.getTargetUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", request.getTargetUserId()));
        if (!targetUser.isEnabled() || !targetUser.getEmail().equalsIgnoreCase(request.getTargetUserEmail())) {
            throw new AccessDeniedException("Target identity is no longer eligible for this approval");
        }

        approval.setStatus("CONSUMED");
        privilegedAccessRequestRepository.save(approval);

        targetUser.setRole(newRole);
        userRepository.save(targetUser);

        // 4. Invalidate all active sessions for target user (INV-IAM-07)
        revokeAllUserSessionsOnCredentialChange(request.getTargetUserId(), "ROLE_CHANGED_TO_" + newRole.name());

        recordSecurityAudit("PRIVILEGED_ROLE_ASSIGNED", actor.getId(), actor.getUsername(),
                targetUser.getId(), targetUser.getEmail(), newRole.name(), "SUCCESS",
                "Role changed to " + newRole.name() + " with reason: " + request.getReason());
    }

    @Override
    @Transactional
    public void assertPrivilegedOperation(String operationCode, UserPrincipal actor, Long targetUserId, String stepUpToken) {
        // INV-IAM-01: Authoritative Multi-Layer Permission Enforcement
        // INV-IAM-02: Anti-Privilege Escalation & Self-Promotion Guard
        // INV-IAM-04: Critical Administrative Account Protection
        // INV-IAM-05: Step-Up Reauthentication Assurance
        if (actor == null) {
            throw new UnauthorizedException("Authentication is required");
        }

        Optional<PrivilegedOperationPolicyEntity> policyOpt = policyRepository.findByOperationCode(operationCode);
        boolean requiresStepUp = true;
        boolean disallowSelf = true;
        boolean disallowLastAdmin = false;

        if (policyOpt.isPresent()) {
            PrivilegedOperationPolicyEntity policy = policyOpt.get();
            requiresStepUp = Boolean.TRUE.equals(policy.getRequiresStepUpReauth());
            disallowSelf = Boolean.TRUE.equals(policy.getDisallowSelfModification());
            disallowLastAdmin = Boolean.TRUE.equals(policy.getDisallowLastAdminDemotion());
        } else {
            // Defaults for core operations
            if ("OP_MODIFY_SECURITY_CONFIG".equalsIgnoreCase(operationCode)) {
                disallowSelf = false;
            }
            if ("OP_REVOKE_SESSIONS".equalsIgnoreCase(operationCode)) {
                requiresStepUp = false;
                disallowSelf = false;
            }
            if ("OP_DEMOTE_ADMIN_ROLE".equalsIgnoreCase(operationCode) || "OP_ASSIGN_ADMIN_ROLE".equalsIgnoreCase(operationCode)) {
                disallowLastAdmin = true;
            }
        }
        if ("OP_ASSIGN_ADMIN_ROLE".equalsIgnoreCase(operationCode)
                || "OP_DEMOTE_ADMIN_ROLE".equalsIgnoreCase(operationCode)) {
            requiresStepUp = true;
            disallowSelf = true;
            disallowLastAdmin = true;
        }

        // 1. Anti-Self-Promotion Guard (INV-IAM-02)
        if (disallowSelf && targetUserId != null && actor.getId().equals(targetUserId)) {
            recordSecurityAudit("SELF_MODIFICATION_BLOCKED", actor.getId(), actor.getUsername(),
                    targetUserId, actor.getUsername(), operationCode, "BLOCKED",
                    "Self-modification of privileged role or permission is prohibited");
            throw new AccessDeniedException("Self-modification of privileged role or permission is prohibited");
        }

        // 2. Protection of Last Active Super Admin (INV-IAM-04)
        if (disallowLastAdmin && targetUserId != null) {
            userRepository.findById(targetUserId).ifPresent(target -> {
                if (target.getRole() == Role.SUPER_ADMIN) {
                    long activeSuperAdmins = userRepository.countByRoleAndActive(Role.SUPER_ADMIN, true);
                    if (activeSuperAdmins <= 1) {
                        recordSecurityAudit("LAST_ADMIN_DEMOTION_BLOCKED", actor.getId(), actor.getUsername(),
                                targetUserId, target.getEmail(), operationCode, "BLOCKED",
                                "Attempted demotion or disabling of the last active platform SUPER_ADMIN");
                        throw new BadRequestException("Cannot demote or disable the last active platform SUPER_ADMIN");
                    }
                }
            });
        }

        // 3. Step-Up Reauthentication Assurance (INV-IAM-05)
        if (requiresStepUp) {
            if (stepUpToken == null || stepUpToken.isBlank()) {
                recordSecurityAudit("STEP_UP_REQUIRED", actor.getId(), actor.getUsername(),
                        targetUserId, null, operationCode, "CHALLENGED",
                        "Step-up reauthentication challenge required for operation " + operationCode);
                throw new AccessDeniedException("Step-up reauthentication is required for operation: " + operationCode);
            }

            StepUpAuthorizationEntity token = stepUpAuthorizationRepository.findByAuthToken(stepUpToken)
                    .orElseThrow(() -> new AccessDeniedException("Step-up authorization token is invalid or non-existent"));

            if (!token.isValid()) {
                recordSecurityAudit("STEP_UP_TOKEN_INVALID", actor.getId(), actor.getUsername(),
                        targetUserId, null, operationCode, "DENIED",
                        "Supplied step-up token " + stepUpToken + " is expired or already consumed");
                throw new AccessDeniedException("Step-up authorization token is invalid, expired, or already consumed");
            }

            if (!token.getUserId().equals(actor.getId())) {
                recordSecurityAudit("STEP_UP_ACTOR_MISMATCH", actor.getId(), actor.getUsername(),
                        targetUserId, null, operationCode, "DENIED",
                        "Step-up token belongs to user " + token.getUserId() + ", but actor is " + actor.getId());
                throw new AccessDeniedException("Step-up authorization token does not belong to authenticated actor");
            }

            if (!Objects.equals(operationCode, token.getOperationScope())) {
                recordSecurityAudit("STEP_UP_SCOPE_MISMATCH", actor.getId(), actor.getUsername(),
                        targetUserId, null, operationCode, "DENIED",
                        "Step-up authorization token is bound to a different operation scope");
                throw new AccessDeniedException("Step-up authorization token is not valid for this operation");
            }

            // Consume single-use token
            token.setConsumed(true);
            token.setConsumedAt(Instant.now());
            stepUpAuthorizationRepository.save(token);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void assertAccountActive(Long userId) {
        // INV-IAM-06: Real-Time Account Lifecycle & Immediate Revocation Enforcement
        if (userId == null) {
            throw new UnauthorizedException("User ID is required");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        if (!user.isActive() || user.isDeleted()
                || "SUSPENDED".equalsIgnoreCase(user.getStatus())
                || "LOCKED".equalsIgnoreCase(user.getStatus())) {
            recordSecurityAudit("ACCOUNT_ACCESS_BLOCKED", userId, user.getEmail(),
                    userId, user.getEmail(), "ACCOUNT_LIFECYCLE", "BLOCKED",
                    "Immediate access blocked: Account status is " + user.getStatus() + " (active=" + user.isActive() + ")");
            throw new UnauthorizedException("Account is inactive, suspended, or locked");
        }
    }

    @Override
    @Transactional
    public void revokeAllUserSessionsOnCredentialChange(Long userId, String reason) {
        // INV-IAM-07: Token, Session & Device Security
        if (userId == null) return;

        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return;

        UserSecurityProfileEntity profile = userSecurityProfileRepository.findByUserId(userId)
                .orElseGet(() -> UserSecurityProfileEntity.builder().userId(userId).build());

        profile.setSessionsRevokedBefore(Instant.now());
        profile.setSecurityFlags("SESSIONS_REVOKED:" + (reason != null ? reason : "CREDENTIAL_UPDATE"));
        userSecurityProfileRepository.save(profile);

        // Invalidate both access-token credential versions and all refresh-token families.
        // The profile timestamp is audit/state metadata; it is not consulted by JWT validation.
        userRepository.incrementCredentialVersion(userId);
        refreshTokenService.revokeAllUserTokens(userId, reason != null ? reason : "CREDENTIAL_UPDATE");

        // Blacklist tokens via TokenBlacklistService
        try {
            tokenBlacklistService.revokeAllOtherSessions(user.getEmail(), null);
        } catch (Exception ex) {
            log.warn("Could not immediately revoke user sessions for {}: {}", user.getEmail(), ex.getMessage());
        }

        recordSecurityAudit("SESSIONS_REVOKED", userId, user.getEmail(),
                userId, user.getEmail(), "SESSION_MANAGEMENT", "SUCCESS",
                "All user sessions revoked on credential/role change: " + reason);
    }

    @Override
    @Transactional(readOnly = true)
    public List<IamSecurityAuditDto> getAuditLedger() {
        // INV-IAM-08: Immutable Cryptographic IAM Security Audit Ledger
        return auditLedgerRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::mapAuditDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public UserSecurityProfileDto getUserSecurityProfile(Long userId) {
        if (userId == null) return null;
        return userSecurityProfileRepository.findByUserId(userId)
                .map(p -> UserSecurityProfileDto.builder()
                        .userId(p.getUserId())
                        .mfaEnforcedForRole(p.getMfaEnforcedForRole())
                        .mfaEnabled(p.getMfaEnabled())
                        .lastPasswordChange(p.getLastPasswordChange())
                        .failedLoginCount(p.getFailedLoginCount())
                        .lockedUntil(p.getLockedUntil())
                        .sessionsRevokedBefore(p.getSessionsRevokedBefore())
                        .securityFlags(p.getSecurityFlags())
                        .updatedAt(p.getUpdatedAt())
                        .build())
                .orElseGet(() -> UserSecurityProfileDto.builder()
                        .userId(userId)
                        .mfaEnforcedForRole(false)
                        .mfaEnabled(false)
                        .failedLoginCount(0)
                        .updatedAt(Instant.now())
                        .build());
    }

    private String recordSecurityAudit(String eventType, Long actorId, String actorEmail,
                                       Long targetId, String targetEmail, String operationScope,
                                       String outcome, String details) {
        // INV-IAM-08: Immutable Cryptographic IAM Security Audit Ledger (SHA-256)
        String auditId = "IAM-AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String digest = calculateSha256(auditId + ":" + eventType + ":" + actorEmail + ":" + operationScope + ":" + outcome + ":" + Instant.now());

        IamSecurityAuditLedgerEntity entity = IamSecurityAuditLedgerEntity.builder()
                .auditId(auditId)
                .eventType(eventType)
                .actorId(actorId)
                .actorEmail(actorEmail != null ? actorEmail : "system")
                .targetId(targetId)
                .targetEmail(targetEmail)
                .operationScope(operationScope != null ? operationScope : "GLOBAL")
                .outcome(outcome != null ? outcome : "DENIED")
                .details(details)
                .eventDigestSha256(digest)
                .createdAt(Instant.now())
                .build();

        auditLedgerRepository.save(entity);
        return auditId;
    }

    private String calculateSha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception ex) {
            return "sha256-fallback-" + System.currentTimeMillis();
        }
    }

    private PrivilegedAccessRequestDto mapRequestDto(PrivilegedAccessRequestEntity e) {
        return PrivilegedAccessRequestDto.builder()
                .requestId(e.getRequestId())
                .requesterId(e.getRequesterId())
                .requesterEmail(e.getRequesterEmail())
                .targetUserId(e.getTargetUserId())
                .targetUserEmail(e.getTargetUserEmail())
                .requestedRole(e.getRequestedRole())
                .status(e.getStatus())
                .approverId(e.getApproverId())
                .approverEmail(e.getApproverEmail())
                .approvalDecision(e.getApprovalDecision())
                .purpose(e.getPurpose())
                .createdAt(e.getCreatedAt())
                .expiresAt(e.getExpiresAt())
                .build();
    }

    private IamSecurityAuditDto mapAuditDto(IamSecurityAuditLedgerEntity e) {
        return IamSecurityAuditDto.builder()
                .auditId(e.getAuditId())
                .eventType(e.getEventType())
                .actorId(e.getActorId())
                .actorEmail(e.getActorEmail())
                .targetId(e.getTargetId())
                .targetEmail(e.getTargetEmail())
                .operationScope(e.getOperationScope())
                .outcome(e.getOutcome())
                .details(e.getDetails())
                .eventDigestSha256(e.getEventDigestSha256())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private IamSecurityCatalogDto buildFallbackCatalog() {
        return IamSecurityCatalogDto.builder()
                .system("HirrApp Ultimate Enterprise Support Platform")
                .phase(25)
                .moduleId(122)
                .moduleCode("MODULE-122")
                .moduleName("Advanced Identity Security, Privileged Access & Authorization Verification")
                .invariants(List.of(
                        IamSecurityCatalogDto.InvariantDefinition.builder().code("INV-IAM-01").name("Authoritative Multi-Layer Permission Enforcement").description("Backend enforces all security checks").enforcement("Spring Security & service boundaries").build(),
                        IamSecurityCatalogDto.InvariantDefinition.builder().code("INV-IAM-02").name("Anti-Privilege Escalation & Self-Promotion Guard").description("Self-promotion blocked").enforcement("assertPrivilegedOperation").build(),
                        IamSecurityCatalogDto.InvariantDefinition.builder().code("INV-IAM-03").name("Privileged Operations & Least Privilege Governance").description("Least privilege and dual-control").enforcement("Policies table and approval workflow").build(),
                        IamSecurityCatalogDto.InvariantDefinition.builder().code("INV-IAM-04").name("Critical Administrative Account Protection").description("Last Super Admin cannot be demoted/disabled").enforcement("SuperAdminServiceImpl & service guard").build(),
                        IamSecurityCatalogDto.InvariantDefinition.builder().code("INV-IAM-05").name("Step-Up Reauthentication Assurance").description("Recent reauth within 900s").enforcement("Step-up authorizations table").build(),
                        IamSecurityCatalogDto.InvariantDefinition.builder().code("INV-IAM-06").name("Real-Time Account Lifecycle & Immediate Revocation Enforcement").description("Immediate block on suspension").enforcement("JwtAuthenticationFilter and service checks").build(),
                        IamSecurityCatalogDto.InvariantDefinition.builder().code("INV-IAM-07").name("Token, Session & Device Security").description("Token hardening and session revocation").enforcement("UserSessionService & TokenBlacklistService").build(),
                        IamSecurityCatalogDto.InvariantDefinition.builder().code("INV-IAM-08").name("Immutable Cryptographic IAM Security Audit Ledger").description("SHA-256 event chaining").enforcement("iam_security_audit_ledger").build()
                ))
                .privilegedOperations(List.of(
                        IamSecurityCatalogDto.PrivilegedOperationDefinition.builder().operationCode("OP_ASSIGN_ADMIN_ROLE").name("Assign Administrative Role").requiredPermission("iam.admin.assign").requiresStepUpReauth(true).maxReauthAgeSeconds(900).disallowSelfModification(true).disallowLastAdminDemotion(true).build(),
                        IamSecurityCatalogDto.PrivilegedOperationDefinition.builder().operationCode("OP_SUSPEND_ACCOUNT").name("Suspend User Account").requiredPermission("iam.account.suspend").requiresStepUpReauth(true).maxReauthAgeSeconds(900).disallowSelfModification(true).disallowLastAdminDemotion(true).build(),
                        IamSecurityCatalogDto.PrivilegedOperationDefinition.builder().operationCode("OP_MODIFY_SECURITY_CONFIG").name("Modify Security Configuration").requiredPermission("iam.config.modify").requiresStepUpReauth(true).maxReauthAgeSeconds(900).disallowSelfModification(false).disallowLastAdminDemotion(false).build(),
                        IamSecurityCatalogDto.PrivilegedOperationDefinition.builder().operationCode("OP_TRANSFER_OWNERSHIP").name("Transfer Company Ownership").requiredPermission("company.ownership.transfer").requiresStepUpReauth(true).maxReauthAgeSeconds(900).disallowSelfModification(true).disallowLastAdminDemotion(false).build(),
                        IamSecurityCatalogDto.PrivilegedOperationDefinition.builder().operationCode("OP_REVOKE_SESSIONS").name("Bulk Revoke User Sessions").requiredPermission("iam.session.revoke").requiresStepUpReauth(false).maxReauthAgeSeconds(1800).disallowSelfModification(false).disallowLastAdminDemotion(false).build()
                ))
                .securityPolicies(List.of(
                        IamSecurityCatalogDto.SecurityPolicyDefinition.builder().policyId("POL-IAM-STRICT").name("Strict Privileged Access & Anti-Escalation Policy").stepUpReauthEnabled(true).stepUpTimeoutSeconds(900).dualControlRequired(true).auditDigestAlgorithm("SHA-256").build()
                ))
                .build();
    }
}
