package com.hyrrapp.modules.integration.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.integration.dto.IntegrationOwnershipDto;
import com.hyrrapp.modules.integration.dto.TransferOwnershipRequest;
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.*;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import com.hyrrapp.modules.integration.service.IntegrationOwnershipService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationOwnershipServiceImpl implements IntegrationOwnershipService {

    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationActivityLogRepository activityLogRepository;
    private final IntegrationAuthorizationService authorizationService;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;

    @Override
    public void validateInvariants(IntegrationInstance instance) {
        if (instance == null) {
            throw new OwnershipInvariantException(null, "Integration instance reference cannot be null");
        }
        if (instance.getScope() == null) {
            throw new OwnershipInvariantException(null, "Integration ownership scope must not be null");
        }

        switch (instance.getScope()) {
            case COMPANY -> {
                if (instance.getCompanyId() == null) {
                    throw new OwnershipInvariantException(IntegrationScope.COMPANY,
                            "Company-scoped integration must reference a non-null companyId");
                }
                if (instance.getUserId() != null) {
                    throw new OwnershipInvariantException(IntegrationScope.COMPANY,
                            "Company-scoped integration must not contain a personal userId reference");
                }
            }
            case PERSONAL_USER -> {
                if (instance.getUserId() == null) {
                    throw new OwnershipInvariantException(IntegrationScope.PERSONAL_USER,
                            "Personal-scoped integration must reference a non-null userId");
                }
                if (instance.getCompanyId() != null) {
                    throw new OwnershipInvariantException(IntegrationScope.PERSONAL_USER,
                            "Personal-scoped integration must not contain a companyId reference");
                }
            }
            case PLATFORM -> {
                if (instance.getCompanyId() != null || instance.getUserId() != null) {
                    throw new OwnershipInvariantException(IntegrationScope.PLATFORM,
                            "Platform-scoped integration must not be bound to individual companyId or userId");
                }
            }
            case SYSTEM -> {
                if (instance.getCompanyId() != null || instance.getUserId() != null) {
                    throw new OwnershipInvariantException(IntegrationScope.SYSTEM,
                            "System-scoped integration must not be bound to user or company owners");
                }
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void verifyAccess(UserPrincipal principal, IntegrationInstance instance, IntegrationCapability requiredCapability) {
        validateInvariants(instance);

        if (principal == null) {
            throw new AccessDeniedException("Authentication required to access integration resources");
        }

        boolean isPlatformAdmin = isPlatformAdmin(principal);

        // Platform Admin has global access across all scopes
        if (isPlatformAdmin) {
            return;
        }

        // PLATFORM and SYSTEM scopes are forbidden to non-platform admins (return 404 for zero leakage)
        if (instance.getScope() == IntegrationScope.PLATFORM || instance.getScope() == IntegrationScope.SYSTEM) {
            throw new ResourceNotFoundException("Integration instance not found: " + instance.getId());
        }

        // COMPANY SCOPE ENFORCEMENT
        if (instance.getScope() == IntegrationScope.COMPANY) {
            Long targetCompanyId = instance.getCompanyId();

            // Verify active membership in this specific company
            Optional<CompanyMember> memberOpt = companyMemberRepository.findByUserIdAndCompanyId(principal.getId(), targetCompanyId);
            if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
                // Deny with 404 to prevent company ID enumeration
                throw new ResourceNotFoundException("Integration instance not found: " + instance.getId());
            }

            // Verify Company status
            Company company = companyRepository.findById(targetCompanyId)
                    .orElseThrow(() -> new ResourceNotFoundException("Owning company not found"));

            if (Boolean.TRUE.equals(company.getDeleted()) || "DELETED".equalsIgnoreCase(company.getStatus())) {
                throw new OwnershipViolationException(
                        String.format("Owning company '%s' is deleted. Access to company integration resources is revoked.", company.getName()));
            }

            if ("SUSPENDED".equalsIgnoreCase(company.getStatus())) {
                boolean isReadOnlyCapability = (requiredCapability == IntegrationCapability.VIEW_DETAILS
                        || requiredCapability == IntegrationCapability.VIEW_OWNERSHIP_METADATA
                        || requiredCapability == IntegrationCapability.VIEW_LOGS
                        || requiredCapability == IntegrationCapability.VIEW_AUDIT_EVENTS);
                if (!isReadOnlyCapability) {
                    throw new OwnershipViolationException(
                            String.format("Owning company '%s' is suspended. Mutations and actions on integrations are prohibited.", company.getName()));
                }
            }

            boolean isOperational = !Boolean.TRUE.equals(company.getDeleted())
                    && !"SUSPENDED".equalsIgnoreCase(company.getStatus())
                    && !"DELETED".equalsIgnoreCase(company.getStatus());
            String canonicalStatus = company.getVerificationStatus();
            if (canonicalStatus == null && "VERIFIED".equalsIgnoreCase(company.getVerification())) {
                canonicalStatus = "APPROVED";
            }
            boolean isApproved = isOperational && "APPROVED".equalsIgnoreCase(canonicalStatus);

            boolean isRestrictedCapability = (requiredCapability == IntegrationCapability.ADD_INTEGRATION
                    || requiredCapability == IntegrationCapability.CONNECT_ACCOUNT
                    || requiredCapability == IntegrationCapability.CONFIGURE_INTEGRATION
                    || requiredCapability == IntegrationCapability.TEST_CONNECTION
                    || requiredCapability == IntegrationCapability.TOGGLE_STATUS
                    || requiredCapability == IntegrationCapability.MANAGE_CREDENTIALS
                    || requiredCapability == IntegrationCapability.MANAGE_WEBHOOKS
                    || requiredCapability == IntegrationCapability.MANAGE_POLICIES);

            if (isRestrictedCapability && !isApproved) {
                throw new OwnershipViolationException(
                        String.format("Owning company '%s' is pending verification approval. Restricted integration capability '%s' is locked until corporate approval.",
                                company.getName(), requiredCapability));
            }

            // Verify role-based capability
            boolean permitted = authorizationService.hasCapability(principal, requiredCapability, IntegrationScope.COMPANY, targetCompanyId);
            if (!permitted) {
                throw new AccessDeniedException(
                        String.format("Your company role does not have permission for capability '%s'", requiredCapability));
            }
        }

        // PERSONAL USER SCOPE ENFORCEMENT
        if (instance.getScope() == IntegrationScope.PERSONAL_USER) {
            if (!instance.getUserId().equals(principal.getId())) {
                // Deny with 404 to protect personal isolation
                throw new ResourceNotFoundException("Integration instance not found: " + instance.getId());
            }

            boolean permitted = authorizationService.hasCapability(principal, requiredCapability, IntegrationScope.PERSONAL_USER, null);
            if (!permitted) {
                throw new AccessDeniedException(
                        String.format("User does not have permission for capability '%s'", requiredCapability));
            }
        }
    }

    @Override
    @Transactional
    public IntegrationOwnershipDto transferOwnership(UserPrincipal principal, Long instanceId, TransferOwnershipRequest request) {
        IntegrationInstance instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));

        // Caller must possess TRANSFER_OWNERSHIP on current instance
        verifyAccess(principal, instance, IntegrationCapability.TRANSFER_OWNERSHIP);

        if (request.getTargetScope() == null) {
            throw new BadRequestException("Target ownership scope must be specified");
        }

        if (request.getTargetScope() == IntegrationScope.SYSTEM) {
            throw new BadRequestException("Integrations cannot be transferred into SYSTEM scope");
        }

        boolean isPlatformAdmin = isPlatformAdmin(principal);
        IntegrationScope currentScope = instance.getScope();
        Long oldCompanyId = instance.getCompanyId();
        Long oldUserId = instance.getUserId();

        switch (request.getTargetScope()) {
            case COMPANY -> {
                if (request.getTargetCompanyId() == null) {
                    throw new BadRequestException("targetCompanyId is required when transferring to COMPANY scope");
                }
                Company targetCompany = companyRepository.findById(request.getTargetCompanyId())
                        .orElseThrow(() -> new BadRequestException("Target company not found: " + request.getTargetCompanyId()));

                if (Boolean.TRUE.equals(targetCompany.getDeleted()) || "SUSPENDED".equalsIgnoreCase(targetCompany.getStatus())) {
                    throw new OwnershipViolationException("Cannot transfer integration to a deleted or suspended company");
                }

                if (!isPlatformAdmin) {
                    // Non-platform admin must be a COMPANY_OWNER or COMPANY_ADMIN of the target company
                    Optional<CompanyMember> targetMemberOpt = companyMemberRepository.findByUserIdAndCompanyId(principal.getId(), targetCompany.getId());
                    if (targetMemberOpt.isEmpty() || targetMemberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
                        throw new AccessDeniedException("You are not an active member of the target company");
                    }
                    CompanyRole targetRole = targetMemberOpt.get().getRole();
                    if (targetRole != CompanyRole.COMPANY_OWNER && targetRole != CompanyRole.COMPANY_ADMIN) {
                        throw new AccessDeniedException("You must be an Owner or Admin of the target company to accept an integration transfer");
                    }
                }

                instance.setScope(IntegrationScope.COMPANY);
                instance.setCompanyId(targetCompany.getId());
                instance.setUserId(null);
            }
            case PERSONAL_USER -> {
                if (request.getTargetUserId() == null) {
                    throw new BadRequestException("targetUserId is required when transferring to PERSONAL_USER scope");
                }
                User targetUser = userRepository.findById(request.getTargetUserId())
                        .orElseThrow(() -> new BadRequestException("Target user not found: " + request.getTargetUserId()));

                if (!targetUser.isActive()) {
                    throw new OwnershipViolationException("Cannot transfer integration to an inactive user account");
                }

                if (!isPlatformAdmin && !targetUser.getId().equals(principal.getId())) {
                    throw new AccessDeniedException("You cannot transfer integration ownership to another user");
                }

                instance.setScope(IntegrationScope.PERSONAL_USER);
                instance.setUserId(targetUser.getId());
                instance.setCompanyId(null);
            }
            case PLATFORM -> {
                if (!isPlatformAdmin) {
                    throw new AccessDeniedException("Only platform administrators can transfer integrations to PLATFORM scope");
                }
                instance.setScope(IntegrationScope.PLATFORM);
                instance.setCompanyId(null);
                instance.setUserId(null);
            }
        }

        // Validate that target invariants hold
        validateInvariants(instance);

        instance.setUpdatedBy(principal.getUsername());
        IntegrationInstance saved = instanceRepository.save(instance);

        // Record audit activity log
        String reasonStr = (request.getReason() != null && !request.getReason().isBlank()) ? request.getReason().trim() : "None";
        String details = String.format("Ownership transferred from %s (company=%s, user=%s) to %s (company=%s, user=%s). Reason: %s",
                currentScope, oldCompanyId, oldUserId,
                saved.getScope(), saved.getCompanyId(), saved.getUserId(),
                reasonStr);

        recordActivity(saved, IntegrationActivityType.OWNERSHIP_TRANSFERRED, principal, details);
        log.info("Ownership transfer complete: instance id={} to scope={} by actor={}", saved.getId(), saved.getScope(), principal.getUsername());

        return buildOwnershipDto(saved, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public IntegrationOwnershipDto getOwnershipMetadata(UserPrincipal principal, Long instanceId) {
        IntegrationInstance instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));

        verifyAccess(principal, instance, IntegrationCapability.VIEW_OWNERSHIP_METADATA);
        return buildOwnershipDto(instance, principal);
    }

    @Override
    @Transactional
    public IntegrationOwnershipDto verifyOwnershipIntegrity(UserPrincipal principal, Long instanceId) {
        IntegrationInstance instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));

        verifyAccess(principal, instance, IntegrationCapability.VIEW_OWNERSHIP_METADATA);

        IntegrationOwnershipDto dto = buildOwnershipDto(instance, principal);

        recordActivity(instance,
                IntegrationActivityType.OWNERSHIP_VERIFIED,
                principal,
                "Ownership integrity audit verified. Valid: " + dto.isInvariantsValid() + ". Issues: " + dto.getIntegrityIssues().size());

        return dto;
    }

    private IntegrationOwnershipDto buildOwnershipDto(IntegrationInstance entity, UserPrincipal principal) {
        List<String> integrityIssues = new ArrayList<>();
        boolean invariantsValid = true;

        try {
            validateInvariants(entity);
        } catch (OwnershipInvariantException e) {
            invariantsValid = false;
            integrityIssues.add(e.getMessage());
        }

        String companyName = null;
        String companyStatus = null;
        boolean companyActive = false;

        if (entity.getCompanyId() != null) {
            Optional<Company> cOpt = companyRepository.findById(entity.getCompanyId());
            if (cOpt.isPresent()) {
                Company c = cOpt.get();
                companyName = c.getName();
                companyStatus = c.getStatus();
                companyActive = (!Boolean.TRUE.equals(c.getDeleted()) && "ACTIVE".equalsIgnoreCase(c.getStatus()));
                if (!companyActive) {
                    integrityIssues.add("Owning company is in inactive or suspended state: " + companyStatus);
                }
            } else {
                invariantsValid = false;
                integrityIssues.add("Foreign key violation: Owning company ID " + entity.getCompanyId() + " does not exist in database");
            }
        }

        String userEmail = null;
        String userName = null;
        boolean userActive = false;

        if (entity.getUserId() != null) {
            Optional<User> uOpt = userRepository.findById(entity.getUserId());
            if (uOpt.isPresent()) {
                User u = uOpt.get();
                userEmail = u.getEmail();
                userName = u.getName();
                userActive = u.isActive();
                if (!userActive) {
                    integrityIssues.add("Owning personal user account is disabled/deactivated");
                }
            } else {
                invariantsValid = false;
                integrityIssues.add("Foreign key violation: Owning user ID " + entity.getUserId() + " does not exist in database");
            }
        }

        boolean isPlatformAdmin = isPlatformAdmin(principal);
        boolean canModify = isPlatformAdmin || authorizationService.hasCapability(principal, IntegrationCapability.CONFIGURE_INTEGRATION, entity.getScope(), entity.getCompanyId());
        boolean canTransfer = isPlatformAdmin || authorizationService.hasCapability(principal, IntegrationCapability.TRANSFER_OWNERSHIP, entity.getScope(), entity.getCompanyId());
        boolean canDisconnect = isPlatformAdmin || authorizationService.hasCapability(principal, IntegrationCapability.DISCONNECT, entity.getScope(), entity.getCompanyId());

        return IntegrationOwnershipDto.builder()
                .instanceId(entity.getId())
                .instanceKey(entity.getInstanceKey())
                .name(entity.getName())
                .providerId(entity.getProviderId())
                .scope(entity.getScope())
                .companyId(entity.getCompanyId())
                .companyName(companyName)
                .companyStatus(companyStatus)
                .companyActive(companyActive)
                .userId(entity.getUserId())
                .userEmail(userEmail)
                .userName(userName)
                .userActive(userActive)
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .callerRole(getUserRoleString(principal))
                .canModify(canModify)
                .canTransfer(canTransfer)
                .canDisconnect(canDisconnect)
                .invariantsValid(invariantsValid)
                .integrityIssues(integrityIssues)
                .build();
    }

    private void recordActivity(IntegrationInstance instance, IntegrationActivityType eventType, UserPrincipal principal, String details) {
        IntegrationActivityLog act = IntegrationActivityLog.builder()
                .instanceId(instance.getId())
                .providerId(instance.getProviderId())
                .eventType(eventType)
                .previousStatus(instance.getStatus())
                .newStatus(instance.getStatus())
                .performedBy(principal.getUsername())
                .userRole(getUserRoleString(principal))
                .scope(instance.getScope())
                .details(details)
                .build();
        activityLogRepository.save(act);
    }

    private String getUserRoleString(UserPrincipal principal) {
        if (principal == null) return "ANONYMOUS";
        if (principal.getRole() != null) return principal.getRole().name();
        return principal.getAuthorities().stream()
                .map(a -> a.getAuthority().replace("ROLE_", ""))
                .findFirst()
                .orElse("USER");
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        if (principal == null) return false;
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN) return true;
        return principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
