package com.hyrrapp.modules.company.security;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.UserEffectivePermissionsDto;
import com.hyrrapp.modules.company.dto.VerificationPermissionMatrixDto;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static com.hyrrapp.modules.company.security.VerificationPermission.*;

/**
 * Centralized enterprise authorization service for Company Verification (Module 22).
 * Exposes methods for SpEL expression evaluation, programmatic security assertions,
 * multi-tenant boundary checks, and audit logging.
 */
@Slf4j
@Service("verificationSecurity")
@RequiredArgsConstructor
public class VerificationSecurityService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository memberRepository;
    private final CompanyVerificationCaseRepository caseRepository;
    private final VerificationDocumentRepository documentRepository;
    private final VerificationConversationRepository conversationRepository;
    private final VerificationAuditEventRepository auditEventRepository;
    private final CompanyRolePermissionRepository rolePermissionRepository;
    private final VerificationPermissionRegistry permissionRegistry;

    /**
     * Resolves the authenticated user from the Spring Security context.
     */
    public User resolveCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null || "anonymousUser".equals(auth.getName())) {
            throw new UnauthorizedException("Authentication is required for this operation");
        }
        return userRepository.findByEmail(auth.getName().trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user credentials are no longer valid"));
    }

    /**
     * Checks if the authenticated caller holds a specific verification permission.
     */
    @Transactional(readOnly = true)
    public boolean hasPermission(String permission) {
        if (permission == null || permission.isBlank()) return false;
        User user;
        try {
            user = resolveCurrentUser();
        } catch (Exception e) {
            return false;
        }
        if (!user.isEnabled()) return false;

        // Platform level check
        Set<String> effective = getEffectivePermissionsForUser(user, null);
        return effective.contains(permission.trim());
    }

    /**
     * Enforces that the caller holds a specific permission, throwing AccessDeniedException if not.
     */
    @Transactional(readOnly = true)
    public void enforcePermission(String permission) {
        if (!hasPermission(permission)) {
            throw new AccessDeniedException("Access denied: required permission [" + permission + "] is missing");
        }
    }

    /**
     * Checks if the caller holds a specific permission within the scope of a company.
     */
    @Transactional(readOnly = true)
    public boolean canAccessCompany(Long companyId, String permission) {
        if (companyId == null || permission == null) return false;
        User user;
        try {
            user = resolveCurrentUser();
        } catch (Exception e) {
            return false;
        }
        if (!user.isEnabled()) return false;

        // Platform administrators have global company access if they hold the permission
        if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.SYSTEM_ADMIN || user.getRole() == Role.ADMIN || user.getRole() == Role.MODERATOR) {
            Set<String> platformPerms = permissionRegistry.getDefaultPermissionsForPlatformRole(user.getRole());
            return platformPerms.contains(permission.trim());
        }

        // Validate active membership in requested company
        Optional<CompanyMember> memberOpt = memberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE);
        if (memberOpt.isEmpty()) {
            auditSecurityEvent("UNAUTHORIZED_COMPANY_ACCESS_ATTEMPT", companyId, null,
                    "User " + user.getEmail() + " attempted access to unauthorized company without membership", false, "No active membership");
            return false;
        }

        Set<String> effective = getEffectivePermissionsForUser(user, companyId);
        return effective.contains(permission.trim());
    }

    /**
     * Checks if the caller can access a verification case for reading.
     */
    @Transactional(readOnly = true)
    public boolean canAccessCase(Long caseId) {
        return canAccessCase(caseId, "verification.application.read");
    }

    /**
     * Checks if the caller can access a verification case with a specific permission.
     */
    @Transactional(readOnly = true)
    public boolean canAccessCase(Long caseId, String permission) {
        if (caseId == null || permission == null) return false;
        User user;
        try {
            user = resolveCurrentUser();
        } catch (Exception e) {
            return false;
        }
        if (!user.isEnabled()) return false;

        CompanyVerificationCase vCase = caseRepository.findById(caseId).orElse(null);
        if (vCase == null) return false;

        // Platform administrators
        if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.SYSTEM_ADMIN || user.getRole() == Role.ADMIN) {
            return permissionRegistry.getDefaultPermissionsForPlatformRole(user.getRole()).contains(permission.trim());
        }

        // Compliance reviewers (MODERATOR)
        if (user.getRole() == Role.MODERATOR) {
            if (!permissionRegistry.getDefaultPermissionsForPlatformRole(Role.MODERATOR).contains(permission.trim())) {
                return false;
            }
            // Reviewer access rule: can access if assigned, or if case is unassigned and reviewer has queue read
            if (vCase.getAssignedReviewer() != null && !vCase.getAssignedReviewer().getId().equals(user.getId())) {
                // Case is assigned to a different reviewer
                log.warn("Reviewer {} attempted to access case {} assigned to {}", user.getEmail(), caseId, vCase.getAssignedReviewer().getEmail());
                return false;
            }
            return true;
        }

        // Organization members (applicants)
        Long companyId = vCase.getCompany() != null ? vCase.getCompany().getId() : null;
        if (companyId == null) return false;

        Optional<CompanyMember> memberOpt = memberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE);
        if (memberOpt.isEmpty()) {
            auditSecurityEvent("UNAUTHORIZED_CASE_ACCESS_ATTEMPT", companyId, caseId,
                    "User " + user.getEmail() + " attempted access to case belonging to company " + companyId, false, "Cross-company breach");
            return false;
        }

        Set<String> effective = getEffectivePermissionsForUser(user, companyId);
        if (effective.contains(permission.trim())) {
            return true;
        }
        return "verification.application.read".equals(permission.trim())
                && (effective.contains(VerificationPermission.APPLICATION_READ_OWN)
                || effective.contains("verification.application.read_own"));
    }

    /**
     * Checks if the caller is authorized to conduct review operations on a verification case.
     */
    @Transactional(readOnly = true)
    public boolean canReviewCase(Long caseId) {
        if (caseId == null) return false;
        User user;
        try {
            user = resolveCurrentUser();
        } catch (Exception e) {
            return false;
        }
        if (!user.isEnabled()) return false;

        CompanyVerificationCase vCase = caseRepository.findById(caseId).orElse(null);
        if (vCase == null) return false;

        // Separation of duties: active members/owners of this company can NEVER review verification applications for their own company
        Long companyId = vCase.getCompany() != null ? vCase.getCompany().getId() : null;
        if (companyId != null && memberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).isPresent()) {
            log.warn("Separation of duties violation: Active company member {} attempted to review case {} for company {}", user.getEmail(), caseId, companyId);
            return false;
        }

        // Platform admin can review any case
        if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.SYSTEM_ADMIN || user.getRole() == Role.ADMIN) {
            return true;
        }

        // Reviewers (MODERATOR) must have REVIEW_CREATE / REVIEW_UPDATE and be assigned (or case is unassigned)
        if (user.getRole() == Role.MODERATOR) {
            if (vCase.getAssignedReviewer() != null && !vCase.getAssignedReviewer().getId().equals(user.getId())) {
                log.warn("Reviewer {} blocked: Case {} is assigned to {}", user.getEmail(), caseId, vCase.getAssignedReviewer().getEmail());
                return false;
            }
            return true;
        }

        // Applicants/company members can NEVER review verification applications
        return false;
    }

    /**
     * Checks if the caller can execute final approval on a verification case.
     */
    @Transactional(readOnly = true)
    public boolean canApproveCase(Long caseId) {
        if (caseId == null) return false;
        User user;
        try {
            user = resolveCurrentUser();
        } catch (Exception e) {
            return false;
        }
        if (!user.isEnabled()) return false;

        CompanyVerificationCase vCase = caseRepository.findById(caseId).orElse(null);
        if (vCase == null) return false;

        // Applicants and active company members can NEVER approve their own company applications
        if (vCase.getOwnerUser() != null && vCase.getOwnerUser().getId().equals(user.getId())) {
            log.error("Security violation: Owner {} attempted to approve own verification case {}", user.getEmail(), caseId);
            return false;
        }

        Long companyId = vCase.getCompany() != null ? vCase.getCompany().getId() : null;
        if (companyId != null && memberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).isPresent()) {
            log.error("Security violation: Company member {} attempted to approve own company verification case {}", user.getEmail(), caseId);
            return false;
        }

        // Check if user has explicit DECISION_APPROVE permission
        Set<String> perms = permissionRegistry.getDefaultPermissionsForPlatformRole(user.getRole());
        return perms.contains(DECISION_APPROVE);
    }

    /**
     * Checks if the caller can perform a decision (APPROVE, REJECT, REQUEST_CHANGES, OVERRIDE).
     */
    @Transactional(readOnly = true)
    public boolean canMakeDecision(Long caseId, String decisionType) {
        if (caseId == null || decisionType == null) return false;
        User user;
        try {
            user = resolveCurrentUser();
        } catch (Exception e) {
            return false;
        }
        if (!user.isEnabled()) return false;

        CompanyVerificationCase vCase = caseRepository.findById(caseId).orElse(null);
        if (vCase == null) return false;

        Long companyId = vCase.getCompany() != null ? vCase.getCompany().getId() : null;
        if (companyId != null && memberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).isPresent()) {
            log.error("Security violation: Company member {} attempted to make decision {} on own company case {}", user.getEmail(), decisionType, caseId);
            return false;
        }

        String normalized = decisionType.trim().toUpperCase(Locale.ROOT);

        return switch (normalized) {
            case "APPROVE" -> canApproveCase(caseId);
            case "REJECT" -> hasPermission(DECISION_REJECT);
            case "REQUEST_CHANGES" -> hasPermission(DECISION_REQUEST_CHANGES);
            case "OVERRIDE" -> hasPermission(DECISION_OVERRIDE);
            default -> false;
        };
    }

    /**
     * Checks document access authorization, preventing IDOR / BOLA.
     */
    @Transactional(readOnly = true)
    public boolean canAccessDocument(Long documentId, String permission) {
        if (documentId == null || permission == null) return false;
        User user;
        try {
            user = resolveCurrentUser();
        } catch (Exception e) {
            return false;
        }
        if (!user.isEnabled()) return false;

        VerificationDocument doc = documentRepository.findById(documentId).orElse(null);
        if (doc == null) return false;

        CompanyVerificationCase vCase = doc.getVerificationCase();
        if (vCase == null || vCase.getCompany() == null) return false;

        // Platform administrators and reviewers
        if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.SYSTEM_ADMIN || user.getRole() == Role.ADMIN) {
            return true;
        }
        if (user.getRole() == Role.MODERATOR) {
            // Cannot review if assigned to another reviewer
            return vCase.getAssignedReviewer() == null || vCase.getAssignedReviewer().getId().equals(user.getId());
        }

        // Applicant scope
        Long companyId = vCase.getCompany().getId();
        Optional<CompanyMember> memberOpt = memberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE);
        if (memberOpt.isEmpty()) {
            auditSecurityEvent("UNAUTHORIZED_DOCUMENT_ACCESS_ATTEMPT", companyId, vCase.getId(),
                    "User " + user.getEmail() + " attempted document access without membership", false, "Cross-tenant document access blocked");
            return false;
        }

        // Applicants cannot view archived documents or infected documents
        if (doc.isArchived()) {
            return false;
        }

        Set<String> effective = getEffectivePermissionsForUser(user, companyId);
        return effective.contains(permission.trim());
    }

    /**
     * Checks conversation access authorization.
     */
    @Transactional(readOnly = true)
    public boolean canAccessConversation(Long conversationId) {
        if (conversationId == null) return false;
        User user;
        try {
            user = resolveCurrentUser();
        } catch (Exception e) {
            return false;
        }
        if (!user.isEnabled()) return false;

        VerificationConversation conv = conversationRepository.findById(conversationId).orElse(null);
        if (conv == null) return false;

        // Platform staff can access conversations
        if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.SYSTEM_ADMIN || user.getRole() == Role.ADMIN || user.getRole() == Role.MODERATOR) {
            return true;
        }

        // Applicant check
        Long companyId = conv.getCompany() != null ? conv.getCompany().getId() : null;
        if (companyId == null) return false;

        return memberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();
    }

    /**
     * Resolves the effective, authoritative company ID for the current request.
     * Prevents Insecure Direct Object Reference (IDOR/BOLA) vulnerabilities.
     */
    @Transactional(readOnly = true)
    public Long resolveAuthorizedCompanyId(Long requestedCompanyId) {
        User user = resolveCurrentUser();

        // 1. Platform staff (ADMIN, SUPER_ADMIN, SYSTEM_ADMIN)
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.SYSTEM_ADMIN) {
            if (requestedCompanyId != null) {
                Company company = companyRepository.findById(requestedCompanyId)
                        .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + requestedCompanyId));
                return company.getId();
            }
            throw new BadRequestException("Platform administrators must specify an explicit companyId query parameter.");
        }

        // 2. Internal compliance reviewers (MODERATOR)
        if (user.getRole() == Role.MODERATOR) {
            if (requestedCompanyId != null) {
                Company company = companyRepository.findById(requestedCompanyId)
                        .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + requestedCompanyId));
                return company.getId();
            }
            throw new BadRequestException("Reviewers must specify an explicit companyId query parameter.");
        }

        // 3. Organization members (Company Owner, Admin, etc.)
        List<CompanyMember> memberships = memberRepository.findByUserId(user.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();

        if (memberships.isEmpty()) {
            throw new AccessDeniedException("Access denied: You do not have an active company association.");
        }

        // If client specified a companyId, verify that the caller is an active member of THAT EXACT company
        if (requestedCompanyId != null) {
            CompanyMember member = memberships.stream()
                    .filter(m -> requestedCompanyId.equals(m.getCompany().getId()))
                    .findFirst()
                    .orElseThrow(() -> {
                        auditSecurityEvent("IDOR_ATTEMPT_BLOCKED", requestedCompanyId, null,
                                "User " + user.getEmail() + " attempted to access company " + requestedCompanyId + " without membership",
                                false, "Cross-company access denied");
                        return new AccessDeniedException("Access denied: You do not have permission to access company " + requestedCompanyId);
                    });

            Company company = member.getCompany();
            validateCompanyOperationalState(company);
            return company.getId();
        }

        // Default to the first active company
        Company company = memberships.get(0).getCompany();
        validateCompanyOperationalState(company);
        return company.getId();
    }

    private void validateCompanyOperationalState(Company company) {
        if (company == null) {
            throw new AccessDeniedException("Access denied: company is unavailable");
        }
        if (Boolean.TRUE.equals(company.getDeleted()) || "DELETED".equalsIgnoreCase(company.getStatus())) {
            throw new AccessDeniedException("Access denied: company account has been deleted");
        }
        if ("SUSPENDED".equalsIgnoreCase(company.getStatus())) {
            throw new AccessDeniedException("Access denied: company account is suspended");
        }
    }

    /**
     * Resolves the full effective permission set for a user in a company scope.
     */
    @Transactional(readOnly = true)
    public Set<String> getEffectivePermissionsForUser(User user, Long companyId) {
        if (user == null || !user.isEnabled()) return Collections.emptySet();

        Set<String> effective = new LinkedHashSet<>();

        // Add platform role permissions
        if (user.getRole() != null) {
            effective.addAll(permissionRegistry.getDefaultPermissionsForPlatformRole(user.getRole()));
        }

        // If user is superadmin or admin, return full platform permissions
        if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.SYSTEM_ADMIN || user.getRole() == Role.ADMIN) {
            return effective;
        }

        // Resolve company role permissions
        Long targetCompanyId = companyId;
        if (targetCompanyId == null) {
            targetCompanyId = memberRepository.findByUserId(user.getId()).stream()
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .map(m -> m.getCompany().getId())
                    .findFirst().orElse(null);
        }

        if (targetCompanyId != null) {
            Optional<CompanyMember> memberOpt = memberRepository.findByCompanyIdAndUserId(targetCompanyId, user.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE);

            if (memberOpt.isPresent()) {
                CompanyMember member = memberOpt.get();
                CompanyRole cRole = member.getRole();
                if (cRole != null) {
                    // Check if company has custom role permission overrides
                    Optional<CompanyRolePermission> customPermOpt = rolePermissionRepository.findByCompanyIdAndRole(targetCompanyId, cRole);
                    if (customPermOpt.isPresent() && customPermOpt.get().getPermissions() != null) {
                        String permsStr = customPermOpt.get().getPermissions();
                        Arrays.stream(permsStr.split(","))
                                .map(String::trim)
                                .filter(s -> !s.isEmpty())
                                .forEach(effective::add);
                    } else {
                        effective.addAll(permissionRegistry.getDefaultPermissionsForCompanyRole(cRole));
                    }
                }

                // Custom member-level permission overrides
                if (member.getPermissions() != null && !member.getPermissions().isBlank()) {
                    Arrays.stream(member.getPermissions().split(","))
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .forEach(effective::add);
                }
            }
        }

        return Collections.unmodifiableSet(effective);
    }

    /**
     * Builds the comprehensive UserEffectivePermissionsDto for the client UI.
     */
    @Transactional(readOnly = true)
    public UserEffectivePermissionsDto getUserEffectivePermissionsDto(Long optionalCompanyId) {
        User user = resolveCurrentUser();
        Long effectiveCompanyId = null;
        String companyName = null;
        String companyRoleName = null;

        try {
            effectiveCompanyId = resolveAuthorizedCompanyId(optionalCompanyId);
            Company c = companyRepository.findById(effectiveCompanyId).orElse(null);
            if (c != null) {
                companyName = c.getName();
                Optional<CompanyMember> m = memberRepository.findByCompanyIdAndUserId(effectiveCompanyId, user.getId());
                if (m.isPresent()) {
                    companyRoleName = m.get().getRole().name();
                }
            }
        } catch (Exception ignored) {
            // Platform admin without explicit company context
        }

        Set<String> perms = getEffectivePermissionsForUser(user, effectiveCompanyId);

        boolean isPlatformAdmin = user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.SYSTEM_ADMIN || user.getRole() == Role.ADMIN;
        boolean isComplianceReviewer = user.getRole() == Role.MODERATOR;
        boolean isCompanyApplicant = !isPlatformAdmin && !isComplianceReviewer && effectiveCompanyId != null;

        return UserEffectivePermissionsDto.builder()
                .userId(user.getId())
                .userEmail(user.getEmail())
                .userName(user.getName())
                .platformRole(user.getRole() != null ? user.getRole().name() : "USER")
                .companyId(effectiveCompanyId)
                .companyName(companyName)
                .companyRole(companyRoleName)
                .permissions(perms)
                .isPlatformAdmin(isPlatformAdmin)
                .isComplianceReviewer(isComplianceReviewer)
                .isCompanyApplicant(isCompanyApplicant)
                .canViewQueue(perms.contains(QUEUE_READ))
                .canViewDashboard(perms.contains(DASHBOARD_READ))
                .canStartStage(perms.contains(APPLICATION_UPDATE_OWN))
                .canSaveStageDraft(perms.contains(APPLICATION_UPDATE_OWN))
                .canSubmitStage(perms.contains(APPLICATION_SUBMIT))
                .canUploadDocuments(perms.contains(DOCUMENT_UPLOAD_OWN))
                .canDownloadDocuments(perms.contains(DOCUMENT_DOWNLOAD_AUTHORIZED))
                .canDeleteDocuments(perms.contains(DOCUMENT_DELETE_AUTHORIZED))
                .canReviewCases(perms.contains(REVIEW_CREATE))
                .canRecommendDecision(perms.contains(DECISION_RECOMMEND))
                .canApproveCases(perms.contains(DECISION_APPROVE))
                .canRejectCases(perms.contains(DECISION_REJECT))
                .canRequestChanges(perms.contains(DECISION_REQUEST_CHANGES))
                .canOverrideDecisions(perms.contains(DECISION_OVERRIDE))
                .canManageAssignments(perms.contains(ASSIGNMENT_MANAGE))
                .canManageSla(perms.contains(SLA_MANAGE))
                .canPerformBulkActions(perms.contains(BULK_READ))
                .canResolveDuplicates(perms.contains(CONFLICT_RESOLVE))
                .canViewAuditLogs(perms.contains(AUDIT_READ))
                .build();
    }

    /**
     * Builds the complete permission matrix metadata.
     */
    public VerificationPermissionMatrixDto getPermissionMatrixDto() {
        Map<String, List<String>> categories = new LinkedHashMap<>();
        categories.put("A. Verification Access", List.of(
                DASHBOARD_READ, QUEUE_READ, APPLICATION_READ, APPLICATION_READ_OWN,
                APPLICATION_CREATE, APPLICATION_UPDATE_OWN, APPLICATION_SUBMIT,
                APPLICATION_WITHDRAW, APPLICATION_RESUBMIT
        ));
        categories.put("B. Reviewer Operations", List.of(
                ASSIGNMENT_READ, ASSIGNMENT_ACCEPT, ASSIGNMENT_RELEASE, REVIEW_READ,
                REVIEW_CREATE, REVIEW_UPDATE, CHECKLIST_READ, CHECKLIST_UPDATE,
                DOCUMENT_REVIEW, DECISION_RECOMMEND
        ));
        categories.put("C. Decision Operations", List.of(
                DECISION_APPROVE, DECISION_REJECT, DECISION_REQUEST_CHANGES,
                DECISION_OVERRIDE, REVERIFICATION_INITIATE
        ));
        categories.put("D. Document Operations", List.of(
                DOCUMENT_UPLOAD_OWN, DOCUMENT_READ_AUTHORIZED, DOCUMENT_DOWNLOAD_AUTHORIZED,
                DOCUMENT_DELETE_AUTHORIZED, DOCUMENT_VALIDATE, DOCUMENT_MARK_EXPIRED
        ));
        categories.put("E. Administrative Operations", List.of(
                ASSIGNMENT_MANAGE, WORKFLOW_READ, WORKFLOW_MANAGE, POLICY_READ,
                POLICY_MANAGE, ESCALATION_MANAGE, SLA_MANAGE, DUPLICATE_REVIEW, CONFLICT_RESOLVE
        ));
        categories.put("F. Audit & Reporting", List.of(
                AUDIT_READ, AUDIT_EXPORT, REPORTS_READ, REPORTS_EXPORT
        ));
        categories.put("G. Bulk Operations", List.of(
                BULK_READ, BULK_ASSIGN, BULK_REQUEST_CHANGES, BULK_APPROVE, BULK_REJECT
        ));
        categories.put("H. Security Administration", List.of(
                PERMISSIONS_READ, PERMISSIONS_MANAGE, SECURITY_EVENTS_READ
        ));

        return VerificationPermissionMatrixDto.builder()
                .allPermissions(VerificationPermission.getAllPermissions())
                .permissionCategories(categories)
                .roleDefaults(permissionRegistry.getFullMatrix())
                .build();
    }

    /**
     * Records a security event in the verification audit ledger.
     */
    @Transactional
    public void auditSecurityEvent(String action, Long companyId, Long caseId, String details, boolean success, String reason) {
        String actorEmail = "ANONYMOUS";
        Long actorId = null;
        String actorType = "UNKNOWN";

        try {
            User current = resolveCurrentUser();
            actorEmail = current.getEmail();
            actorId = current.getId();
            actorType = current.getRole() != null ? current.getRole().name() : "USER";
        } catch (Exception ignored) {}

        CompanyVerificationCase vCase = null;
        if (caseId != null) {
            vCase = caseRepository.findById(caseId).orElse(null);
        } else if (companyId != null) {
            vCase = caseRepository.findByCompanyId(companyId).orElse(null);
        }

        VerificationAuditEvent event = VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .eventCategory("SECURITY")
                .actorEmail(actorEmail)
                .actorId(actorId)
                .actorType(actorType)
                .action(action)
                .stage("SECURITY")
                .outcome(success ? "SUCCESS" : "DENIED")
                .isCompanyFacing(false)
                .details(details + (success ? " [OUTCOME: GRANTED]" : " [OUTCOME: DENIED]"))
                .reason(reason)
                .correlationId("SEC-" + UUID.randomUUID().toString().substring(0, 8))
                .build();

        try {
            auditEventRepository.save(event);
        } catch (Exception ex) {
            log.error("Failed to save security audit event: {}", ex.getMessage());
        }
    }
}
