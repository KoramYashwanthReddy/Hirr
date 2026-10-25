package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.tenant.TenantSecurityAuditLogger;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyOperationalStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyOwnershipTransferService;
import com.hyrrapp.modules.company.service.CompanyTenantService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyTenantServiceImpl implements CompanyTenantService {

    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final ObjectProvider<TransactionalOutboxService> outboxServiceProvider;
    private final ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;
    private final ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider;
    private final ObjectProvider<TenantSecurityAuditLogger> tenantAuditLoggerProvider;
    private final CompanyOwnershipTransferService ownershipTransferService;

    @Override
    @Transactional(readOnly = true)
    public CompanyTenantDetailsResponse getTenantDetails(Long companyId) {
        Company company = findCompanyOrThrow(companyId);
        return mapToTenantResponse(company);
    }

    @Override
    @Transactional
    public CompanyTenantDetailsResponse updateCompanyProfile(Long companyId, UpdateCompanyProfileRequest request, String actorEmail) {
        Company company = findCompanyOrThrow(companyId);

        if (request.getName() != null && !request.getName().isBlank()) {
            company.setName(request.getName().trim());
        }
        if (request.getLegalRegisteredName() != null && !request.getLegalRegisteredName().isBlank()) {
            company.setLegalRegisteredName(request.getLegalRegisteredName().trim());
        }
        if (request.getTagline() != null) {
            company.setTagline(request.getTagline().trim());
        }
        if (request.getDescription() != null) {
            company.setDescription(request.getDescription().trim());
        }
        if (request.getIndustry() != null) {
            company.setIndustry(request.getIndustry().trim());
        }
        if (request.getCompanySize() != null) {
            company.setCompanySize(request.getCompanySize().trim());
        }
        if (request.getFoundedYear() != null) {
            company.setFoundedYear(request.getFoundedYear());
        }
        if (request.getCompanyType() != null) {
            company.setCompanyType(request.getCompanyType().trim());
        }
        if (request.getWebsite() != null) {
            company.setWebsite(request.getWebsite().trim());
        }
        if (request.getPhone() != null) {
            company.setPhone(request.getPhone().trim());
        }
        if (request.getAddress() != null) {
            company.setAddress(request.getAddress().trim());
        }
        if (request.getCity() != null) {
            company.setCity(request.getCity().trim());
        }
        if (request.getState() != null) {
            company.setState(request.getState().trim());
        }
        if (request.getCountry() != null) {
            company.setCountry(request.getCountry().trim());
        }
        if (request.getPostalCode() != null) {
            company.setPostalCode(request.getPostalCode().trim());
        }
        if (request.getBusinessRegistrationNo() != null) {
            company.setBusinessRegistrationNo(request.getBusinessRegistrationNo().trim());
        }
        if (request.getTaxIdEin() != null) {
            company.setTaxIdEin(request.getTaxIdEin().trim());
        }
        if (request.getLinkedinUrl() != null) {
            company.setSocialLinkedin(request.getLinkedinUrl().trim());
        }
        if (request.getTwitterUrl() != null) {
            company.setSocialTwitter(request.getTwitterUrl().trim());
        }
        if (request.getInstagramUrl() != null) {
            company.setSocialInstagram(request.getInstagramUrl().trim());
        }
        if (request.getYoutubeUrl() != null) {
            company.setSocialYoutube(request.getYoutubeUrl().trim());
        }

        Company updated = companyRepository.save(company);

        // Transactional cache invalidation
        CacheInvalidationService cacheInvalidationService = cacheInvalidationServiceProvider.getIfAvailable();
        if (cacheInvalidationService != null) {
            cacheInvalidationService.invalidateCompanyDashboard(companyId);
        }

        // Outbox domain event publication
        publishCompanyOutboxEvent("company.profile.updated", updated, "Profile attributes updated", actorEmail);

        // Audit logging
        logAuditAction(actorEmail, updated.getId(), updated.getEmail(), "UPDATE_COMPANY_PROFILE", "Updated company profile details for " + updated.getName());

        return mapToTenantResponse(updated);
    }

    @Override
    @Transactional
    public CompanyTenantDetailsResponse updateLifecycleStatus(Long companyId, CompanyLifecycleTransitionRequest request, String actorEmail) {
        Company company = findCompanyOrThrow(companyId);
        CompanyOperationalStatus targetStatus = request.getTargetStatus();
        String reason = request.getReason();

        if (targetStatus == null) {
            throw new BadRequestException("Target operational status must not be null");
        }

        CompanyOperationalStatus currentStatus = parseOperationalStatus(company.getStatus());

        if (currentStatus == targetStatus) {
            return mapToTenantResponse(company);
        }

        validateLifecycleTransition(currentStatus, targetStatus, company);

        company.setStatus(targetStatus.name());
        if (targetStatus == CompanyOperationalStatus.DEACTIVATED) {
            company.setDeleted(true);
            company.setDeletedAt(LocalDateTime.now());
        } else if (Boolean.TRUE.equals(company.getDeleted()) && targetStatus == CompanyOperationalStatus.ACTIVE) {
            company.setDeleted(false);
            company.setDeletedAt(null);
        }

        if (request.getAdminNotes() != null && !request.getAdminNotes().isBlank()) {
            company.setAdminNotes(request.getAdminNotes().trim());
        }

        Company saved = companyRepository.save(company);

        // Cache eviction
        CacheInvalidationService cacheService = cacheInvalidationServiceProvider.getIfAvailable();
        if (cacheService != null) {
            cacheService.invalidateCompanyDashboard(companyId);
            cacheService.invalidateCompanyVerification(companyId);
        }

        // Event type mapping
        String eventType = switch (targetStatus) {
            case ACTIVE -> "company.activated";
            case SUSPENDED -> "company.suspended";
            case DEACTIVATED -> "company.deactivated";
            default -> "company.lifecycle.updated";
        };

        publishCompanyOutboxEvent(eventType, saved, reason, actorEmail);
        logAuditAction(actorEmail, saved.getId(), saved.getEmail(), "LIFECYCLE_STATUS_CHANGED",
                "Transitioned status from " + currentStatus + " to " + targetStatus + " (Reason: " + reason + ")");

        log.info("Company {} (id={}) transitioned lifecycle status: {} -> {} by {}",
                saved.getName(), saved.getId(), currentStatus, targetStatus, actorEmail);

        return mapToTenantResponse(saved);
    }

    @Override
    @Transactional
    public CompanyTenantDetailsResponse activateCompany(Long companyId, String reason, String actorEmail) {
        return updateLifecycleStatus(companyId, CompanyLifecycleTransitionRequest.builder()
                .targetStatus(CompanyOperationalStatus.ACTIVE)
                .reason(reason != null ? reason : "Operational activation requested")
                .build(), actorEmail);
    }

    @Override
    @Transactional
    public CompanyTenantDetailsResponse suspendCompany(Long companyId, String reason, String actorEmail) {
        return updateLifecycleStatus(companyId, CompanyLifecycleTransitionRequest.builder()
                .targetStatus(CompanyOperationalStatus.SUSPENDED)
                .reason(reason != null ? reason : "Administrative suspension applied")
                .build(), actorEmail);
    }

    @Override
    @Transactional
    public CompanyTenantDetailsResponse deactivateCompany(Long companyId, String reason, String actorEmail) {
        return updateLifecycleStatus(companyId, CompanyLifecycleTransitionRequest.builder()
                .targetStatus(CompanyOperationalStatus.DEACTIVATED)
                .reason(reason != null ? reason : "Administrative deactivation applied")
                .build(), actorEmail);
    }

    @Override
    @Transactional
    public CompanyTenantDetailsResponse restoreCompany(Long companyId, String reason, String actorEmail) {
        Company company = findCompanyOrThrow(companyId);
        company.setDeleted(false);
        company.setDeletedAt(null);
        company.setStatus(CompanyOperationalStatus.ACTIVE.name());
        Company saved = companyRepository.save(company);

        CacheInvalidationService cacheService = cacheInvalidationServiceProvider.getIfAvailable();
        if (cacheService != null) {
            cacheService.invalidateCompanyDashboard(companyId);
        }

        publishCompanyOutboxEvent("company.activated", saved, "Company restored from deactivated status: " + reason, actorEmail);
        logAuditAction(actorEmail, saved.getId(), saved.getEmail(), "RESTORE_COMPANY", "Restored company: " + saved.getName());

        return mapToTenantResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public void validateFinalOwnerProtection(Long companyId, Long memberId) {
        if (!canRemoveMember(companyId, memberId)) {
            throw new IllegalStateException("Cannot remove or demote the final active company owner. Transfer company ownership first.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canRemoveMember(Long companyId, Long memberId) {
        CompanyMember target = companyMemberRepository.findById(memberId).orElse(null);
        if (target == null || target.getRole() != CompanyRole.COMPANY_OWNER) {
            return true; // Non-owner members can be safely removed/demoted
        }

        long activeOwnerCount = companyMemberRepository.countByCompanyIdAndRoleAndStatus(
                companyId, CompanyRole.COMPANY_OWNER, CompanyMemberStatus.ACTIVE);

        return activeOwnerCount > 1;
    }

    @Override
    @Transactional
    public OwnershipTransferResponse directOwnershipTransfer(Long companyId, Long proposedOwnerUserId, String actorEmail) {
        Company company = findCompanyOrThrow(companyId);

        if (Boolean.TRUE.equals(company.getDeleted()) || "DELETED".equalsIgnoreCase(company.getStatus())
                || "SUSPENDED".equalsIgnoreCase(company.getStatus())) {
            throw new BadRequestException("Ownership cannot be transferred for an inactive or suspended company");
        }

        User proposedUser = userRepository.findById(proposedOwnerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Proposed owner user not found: " + proposedOwnerUserId));

        if (!proposedUser.isEnabled()) {
            throw new BadRequestException("Proposed owner account is disabled");
        }

        // Verify proposed owner is an active member
        CompanyMember proposedMember = companyMemberRepository.findByCompanyIdAndUserId(companyId, proposedOwnerUserId)
                .orElseThrow(() -> new BadRequestException("Proposed owner must be an active member of the company"));

        if (proposedMember.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new BadRequestException("Proposed owner membership is currently inactive");
        }

        if (proposedMember.getRole() == CompanyRole.COMPANY_OWNER) {
            throw new BadRequestException("Designated member is already a Company Owner");
        }

        // Find current owners
        List<CompanyMember> currentOwners = companyMemberRepository.findByCompanyIdAndRoleAndStatus(
                companyId, CompanyRole.COMPANY_OWNER, CompanyMemberStatus.ACTIVE);

        // Promote new owner
        proposedMember.setRole(CompanyRole.COMPANY_OWNER);
        companyMemberRepository.save(proposedMember);

        // Demote existing owners to COMPANY_ADMIN (ensuring atomic transition)
        for (CompanyMember oldOwner : currentOwners) {
            if (!oldOwner.getUser().getId().equals(proposedOwnerUserId)) {
                oldOwner.setRole(CompanyRole.COMPANY_ADMIN);
                companyMemberRepository.save(oldOwner);
            }
        }

        // Update company primary contact
        company.setContactPersonName(proposedUser.getName());
        company.setContactEmail(proposedUser.getEmail());
        companyRepository.save(company);

        // Update user global role if applicable
        if (proposedUser.getRole() == Role.USER) {
            proposedUser.setRole(Role.COMPANY_OWNER);
            userRepository.save(proposedUser);
        }

        // Cache eviction
        CacheInvalidationService cacheService = cacheInvalidationServiceProvider.getIfAvailable();
        if (cacheService != null) {
            cacheService.invalidateCompanyDashboard(companyId);
        }

        // Outbox event publication
        publishCompanyOutboxEvent("company.owner.transferred", company,
                "Ownership transferred to " + proposedUser.getEmail(), actorEmail);

        logAuditAction(actorEmail, company.getId(), company.getEmail(), "DIRECT_OWNERSHIP_TRANSFER",
                "Transferred company ownership to " + proposedUser.getName() + " (" + proposedUser.getEmail() + ")");

        log.info("Direct ownership transfer completed for company {} (id={}) to user {}",
                company.getName(), companyId, proposedUser.getEmail());

        return OwnershipTransferResponse.builder()
                .id(0L)
                .companyId(companyId)
                .companyName(company.getName())
                .proposedOwnerEmail(proposedUser.getEmail())
                .proposedOwnerName(proposedUser.getName())
                .status(com.hyrrapp.modules.company.entity.OwnershipTransferStatus.ACCEPTED)
                .expiresAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .build();
    }

    // ==========================================
    // INTERNAL HELPERS
    // ==========================================

    private Company findCompanyOrThrow(Long companyId) {
        if (companyId == null) {
            throw new BadRequestException("Company identifier is required");
        }
        return companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + companyId));
    }

    private CompanyOperationalStatus parseOperationalStatus(String statusStr) {
        if (statusStr == null || statusStr.isBlank()) {
            return CompanyOperationalStatus.PENDING_ACTIVATION;
        }
        try {
            return CompanyOperationalStatus.fromString(statusStr);
        } catch (Exception ex) {
            if ("APPROVED".equalsIgnoreCase(statusStr)) return CompanyOperationalStatus.ACTIVE;
            if ("DELETED".equalsIgnoreCase(statusStr)) return CompanyOperationalStatus.DEACTIVATED;
            return CompanyOperationalStatus.PENDING_ACTIVATION;
        }
    }

    private void validateLifecycleTransition(CompanyOperationalStatus from, CompanyOperationalStatus to, Company company) {
        // Validation guards against illegal state changes
        if (from == CompanyOperationalStatus.DEACTIVATED && to != CompanyOperationalStatus.ACTIVE) {
            throw new BadRequestException("Deactivated companies can only be transitioned back to ACTIVE via explicit restoration");
        }

        if (from == CompanyOperationalStatus.PENDING_ACTIVATION && to == CompanyOperationalStatus.ACTIVE) {
            // Check if rejected
            if ("REJECTED".equalsIgnoreCase(company.getVerificationStatus())) {
                throw new BadRequestException("Cannot activate a company whose compliance verification was explicitly REJECTED");
            }
        }
    }

    private CompanyTenantDetailsResponse mapToTenantResponse(Company company) {
        // Resolve primary owner details
        List<CompanyMember> owners = companyMemberRepository.findByCompanyIdAndRoleAndStatus(
                company.getId(), CompanyRole.COMPANY_OWNER, CompanyMemberStatus.ACTIVE);

        Long ownerId = null;
        String ownerEmail = null;
        String ownerName = null;

        if (!owners.isEmpty()) {
            User u = owners.get(0).getUser();
            if (u != null) {
                ownerId = u.getId();
                ownerEmail = u.getEmail();
                ownerName = u.getName();
            }
        }

        return CompanyTenantDetailsResponse.builder()
                .tenantId(company.getId()) // Canonical 1:1 mapping
                .companyId(company.getId())
                .companyName(company.getName())
                .legalRegisteredName(company.getLegalRegisteredName() != null ? company.getLegalRegisteredName() : company.getName())
                .domain(company.getDomain())
                .website(company.getWebsite())
                .industry(company.getIndustry())
                .companySize(company.getCompanySize())
                .email(company.getEmail())
                .phone(company.getPhone())
                .country(company.getCountry())
                .state(company.getState())
                .city(company.getCity())
                .address(company.getAddress())
                .description(company.getDescription())
                .logoUrl(company.getLogoUrl())
                .operationalStatus(parseOperationalStatus(company.getStatus()))
                .verificationStatus(company.getVerificationStatus() != null ? company.getVerificationStatus() : "DRAFT")
                .membersCount(company.getMembersCount() != null ? company.getMembersCount() : 1)
                .jobsCount(company.getJobsCount() != null ? company.getJobsCount() : 0)
                .ownerUserId(ownerId)
                .ownerEmail(ownerEmail)
                .ownerName(ownerName)
                .riskLevel(company.getRiskLevel() != null ? company.getRiskLevel() : "LOW")
                .riskScore(company.getRiskScore() != null ? company.getRiskScore() : 0)
                .createdAt(company.getCreatedAt())
                .updatedAt(company.getUpdatedAt())
                .build();
    }

    private void publishCompanyOutboxEvent(String eventType, Company company, String reason, String actorEmail) {
        TransactionalOutboxService outboxService = outboxServiceProvider.getIfAvailable();
        if (outboxService == null) {
            log.debug("TransactionalOutboxService unavailable; skipping outbox emission for {}", eventType);
            return;
        }

        String correlationId = MDC.get("correlationId");
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("companyId", company.getId());
        payload.put("companyName", company.getName());
        payload.put("domain", company.getDomain());
        payload.put("status", company.getStatus());
        payload.put("verificationStatus", company.getVerificationStatus());
        payload.put("reason", reason);
        payload.put("actorEmail", actorEmail);
        payload.put("occurredAt", LocalDateTime.now().toString());

        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .eventVersion(1)
                .occurredAt(Instant.now())
                .producer("company-service")
                .correlationId(correlationId)
                .tenantId(company.getId())
                .aggregateType("Company")
                .aggregateId(String.valueOf(company.getId()))
                .payload(payload)
                .build();

        try {
            outboxService.recordEnvelope(envelope);
            log.info("Recorded Outbox event: type={}, companyId={}, correlationId={}",
                    eventType, company.getId(), correlationId);
        } catch (Exception ex) {
            log.error("Failed to record outbox event {} for companyId {}: {}", eventType, company.getId(), ex.getMessage(), ex);
        }
    }

    private void logAuditAction(String actorEmail, Long companyId, String targetIdentifier, String action, String description) {
        SuperAdminAuditLogService auditLogService = auditLogServiceProvider.getIfAvailable();
        if (auditLogService != null) {
            auditLogService.logAction(null, actorEmail, companyId, targetIdentifier, action, description);
        }
    }
}
