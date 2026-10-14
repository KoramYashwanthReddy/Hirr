package com.hyrrapp.modules.integration.consent.service.impl;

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
import com.hyrrapp.modules.integration.consent.dto.*;
import com.hyrrapp.modules.integration.consent.entity.IntegrationConsent;
import com.hyrrapp.modules.integration.consent.entity.IntegrationConsentHistory;
import com.hyrrapp.modules.integration.consent.model.ConsentStatus;
import com.hyrrapp.modules.integration.consent.model.ProviderAuthStatus;
import com.hyrrapp.modules.integration.consent.repository.IntegrationConsentHistoryRepository;
import com.hyrrapp.modules.integration.consent.repository.IntegrationConsentRepository;
import com.hyrrapp.modules.integration.consent.service.IntegrationConsentService;
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.IntegrationActivityType;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.oauth.config.OAuthProviderConfig;
import com.hyrrapp.modules.integration.oauth.config.OAuthProviderConfigRegistry;
import com.hyrrapp.modules.integration.oauth.entity.IntegrationExternalAccount;
import com.hyrrapp.modules.integration.oauth.repository.IntegrationExternalAccountRepository;
import com.hyrrapp.modules.integration.oauth.service.IntegrationOAuthService;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service("integrationConsentService")
@RequiredArgsConstructor
public class IntegrationConsentServiceImpl implements IntegrationConsentService {

    private final IntegrationConsentRepository consentRepository;
    private final IntegrationConsentHistoryRepository historyRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationAuthorizationService authorizationService;
    private final IntegrationExternalAccountRepository externalAccountRepository;
    private final IntegrationOAuthService oauthService;
    private final OAuthProviderConfigRegistry oauthProviderConfigRegistry;
    private final IntegrationActivityLogRepository activityLogRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;

    @Override
    @Transactional
    public ConsentResponseDto createConsentRequest(UserPrincipal principal, CreateConsentRequest request) {
        validatePrincipal(principal);
        if (request.getInstanceId() == null) {
            throw new BadRequestException("instanceId is required");
        }
        if (request.getRequestedScopes() == null || request.getRequestedScopes().isEmpty()) {
            throw new BadRequestException("At least one requested scope is required");
        }

        IntegrationInstance instance = instanceRepository.findById(request.getInstanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + request.getInstanceId()));

        // Validate actor has authority over this instance's ownership scope
        validateActorCanViewInstance(principal, instance);

        // Sanitize requested scopes
        Set<String> sanitizedScopes = request.getRequestedScopes().stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());

        if (sanitizedScopes.isEmpty()) {
            throw new BadRequestException("Requested scopes cannot be empty");
        }

        // Check if there is an existing PENDING request for this instance
        List<IntegrationConsent> pendingList = consentRepository.findPendingByInstanceId(instance.getId());
        IntegrationConsent consent;

        int expiresInDays = request.getExpiresInDays() != null && request.getExpiresInDays() > 0 ? request.getExpiresInDays() : 365;
        LocalDateTime expiresAt = LocalDateTime.now().plusDays(expiresInDays);

        if (!pendingList.isEmpty()) {
            // Update the existing pending consent request
            consent = pendingList.get(0);
            consent.setRequestedScopes(String.join(",", sanitizedScopes));
            consent.setAccessPurpose(request.getAccessPurpose());
            consent.setExpiresAt(expiresAt);
            if (request.getAuthorizationMethod() != null) {
                consent.setAuthorizationMethod(request.getAuthorizationMethod());
            }
            if (request.getDisclosureVersion() != null) {
                consent.setDisclosureVersion(request.getDisclosureVersion());
            }
            log.info("Updated existing pending consent request {} for instance {}", consent.getConsentKey(), instance.getId());
        } else {
            consent = IntegrationConsent.builder()
                    .instanceId(instance.getId())
                    .providerId(instance.getProviderId())
                    .scope(instance.getScope())
                    .companyId(instance.getCompanyId())
                    .userId(instance.getUserId() != null ? instance.getUserId() : principal.getId())
                    .requestingUserId(principal.getId())
                    .requestedScopes(String.join(",", sanitizedScopes))
                    .status(ConsentStatus.PENDING)
                    .accessPurpose(request.getAccessPurpose())
                    .disclosureVersion(request.getDisclosureVersion() != null ? request.getDisclosureVersion() : "v1.0")
                    .authorizationMethod(request.getAuthorizationMethod() != null ? request.getAuthorizationMethod() : com.hyrrapp.modules.integration.consent.model.AuthorizationMethod.OAUTH2_PKCE)
                    .providerAuthStatus(ProviderAuthStatus.PENDING_VERIFICATION)
                    .expiresAt(expiresAt)
                    .remoteRevocationStatus("NOT_ATTEMPTED")
                    .build();
            consent = consentRepository.save(consent);
            log.info("Created new pending consent request {} for instance {}", consent.getConsentKey(), instance.getId());
        }

        recordHistory(consent, null, ConsentStatus.PENDING, principal, "CONSENT_REQUEST_CREATED",
                "Created consent request for scopes: " + consent.getRequestedScopes(), null);

        recordAuditLog(consent, principal, "Initiated consent request for instance " + instance.getName() + " with " + sanitizedScopes.size() + " scopes");

        return mapToDto(consent, instance, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public ConsentResponseDto getConsent(UserPrincipal principal, String consentKeyOrId) {
        validatePrincipal(principal);
        IntegrationConsent consent = resolveConsent(consentKeyOrId);
        IntegrationInstance instance = instanceRepository.findById(consent.getInstanceId()).orElse(null);

        validateActorCanViewConsent(principal, consent);

        return mapToDto(consent, instance, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ConsentResponseDto> listConsents(
            UserPrincipal principal,
            IntegrationScope scope,
            Long companyId,
            ConsentStatus status,
            Pageable pageable) {

        validatePrincipal(principal);

        boolean isPlatformAdmin = isPlatformAdmin(principal);

        // Scope resolution
        if (scope == null) {
            scope = isPlatformAdmin ? IntegrationScope.PLATFORM : (companyId != null ? IntegrationScope.COMPANY : IntegrationScope.PERSONAL_USER);
        }

        Page<IntegrationConsent> consentPage;

        if (scope == IntegrationScope.PLATFORM) {
            if (!isPlatformAdmin) {
                throw new AccessDeniedException("Only Platform Administrators can view PLATFORM scoped consents");
            }
            consentPage = (status != null)
                    ? consentRepository.findByScopeAndStatus(IntegrationScope.PLATFORM, status, pageable)
                    : consentRepository.findByScope(IntegrationScope.PLATFORM, pageable);
        } else if (scope == IntegrationScope.COMPANY) {
            final Long effectiveCompanyId = (companyId != null) ? companyId : authorizationService.resolvePrimaryCompanyId(principal);
            if (effectiveCompanyId == null || (!isPlatformAdmin && !authorizationService.canAccessScope(principal, IntegrationScope.COMPANY, effectiveCompanyId))) {
                throw new AccessDeniedException("Access denied: Not authorized for company " + effectiveCompanyId);
            }
            consentPage = (status != null)
                    ? consentRepository.findByScopeAndCompanyIdAndStatus(IntegrationScope.COMPANY, effectiveCompanyId, status, pageable)
                    : consentRepository.findByScopeAndCompanyId(IntegrationScope.COMPANY, effectiveCompanyId, pageable);
        } else {
            // PERSONAL_USER
            consentPage = (status != null)
                    ? consentRepository.findByScopeAndUserIdAndStatus(IntegrationScope.PERSONAL_USER, principal.getId(), status, pageable)
                    : consentRepository.findByScopeAndUserId(IntegrationScope.PERSONAL_USER, principal.getId(), pageable);
        }

        // Preload instances
        Set<Long> instanceIds = consentPage.getContent().stream()
                .map(IntegrationConsent::getInstanceId)
                .collect(Collectors.toSet());
        Map<Long, IntegrationInstance> instanceMap = instanceRepository.findAllById(instanceIds).stream()
                .collect(Collectors.toMap(IntegrationInstance::getId, i -> i));

        List<ConsentResponseDto> dtos = consentPage.getContent().stream()
                .map(c -> mapToDto(c, instanceMap.get(c.getInstanceId()), principal))
                .toList();

        return new PageImpl<>(dtos, pageable, consentPage.getTotalElements());
    }

    @Override
    @Transactional
    public ConsentResponseDto approveConsent(UserPrincipal principal, String consentKeyOrId, ApproveConsentRequest request) {
        validatePrincipal(principal);
        IntegrationConsent consent = resolveConsent(consentKeyOrId);
        Long instanceId = consent.getInstanceId();
        IntegrationInstance instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));

        // Verify management authority
        validateActorCanManageConsent(principal, consent);

        if (consent.getStatus() != ConsentStatus.PENDING) {
            throw new BadRequestException("Only PENDING consent requests can be approved. Current status: " + consent.getStatus());
        }

        Set<String> requestedSet = consent.getRequestedScopesSet();
        Set<String> approvedSet;

        if (request != null && request.getApprovedScopes() != null && !request.getApprovedScopes().isEmpty()) {
            approvedSet = request.getApprovedScopes().stream().map(String::trim).collect(Collectors.toSet());
            // Ensure no unauthorized scope escalation (cannot approve scopes not requested)
            if (!requestedSet.containsAll(approvedSet)) {
                Set<String> unrequested = new HashSet<>(approvedSet);
                unrequested.removeAll(requestedSet);
                throw new BadRequestException("Cannot approve scopes that were not requested: " + unrequested);
            }
        } else {
            approvedSet = new HashSet<>(requestedSet);
        }

        ConsentStatus prevStatus = consent.getStatus();
        consent.setStatus(ConsentStatus.APPROVED);
        consent.setGrantedScopes(String.join(",", approvedSet));
        consent.setApprovedAt(LocalDateTime.now());
        consent.setApprovedByUserId(principal.getId());

        // Coordinate provider authorization status with Module 10 external account if present
        Optional<IntegrationExternalAccount> extAccOpt = externalAccountRepository.findByInstanceId(instance.getId());
        if (extAccOpt.isPresent()) {
            consent.setProviderAuthStatus(ProviderAuthStatus.VERIFIED);
        } else {
            consent.setProviderAuthStatus(ProviderAuthStatus.PENDING_VERIFICATION);
        }

        consent = consentRepository.save(consent);

        recordHistory(consent, prevStatus, ConsentStatus.APPROVED, principal, "CONSENT_APPROVED",
                "Consent approved for scopes: " + consent.getGrantedScopes() + (request != null && request.getNotes() != null ? ". Notes: " + request.getNotes() : ""),
                consent.getGrantedScopes());

        recordAuditLog(consent, principal, "Approved consent for instance " + instance.getName() + " granting scopes: " + consent.getGrantedScopes());

        log.info("Consent {} approved by user {} for instance {}", consent.getConsentKey(), principal.getUsername(), instance.getId());
        return mapToDto(consent, instance, principal);
    }

    @Override
    @Transactional
    public ConsentResponseDto rejectConsent(UserPrincipal principal, String consentKeyOrId, RejectConsentRequest request) {
        validatePrincipal(principal);
        if (request == null || request.getReason() == null || request.getReason().isBlank()) {
            throw new BadRequestException("Rejection reason is required");
        }

        IntegrationConsent consent = resolveConsent(consentKeyOrId);
        IntegrationInstance instance = instanceRepository.findById(consent.getInstanceId()).orElse(null);

        validateActorCanManageConsent(principal, consent);

        if (consent.getStatus() != ConsentStatus.PENDING) {
            throw new BadRequestException("Only PENDING consent requests can be rejected. Current status: " + consent.getStatus());
        }

        ConsentStatus prevStatus = consent.getStatus();
        consent.setStatus(ConsentStatus.REJECTED);
        consent.setRejectedAt(LocalDateTime.now());
        consent.setRejectedByUserId(principal.getId());
        consent.setRejectionReason(request.getReason());

        consent = consentRepository.save(consent);

        recordHistory(consent, prevStatus, ConsentStatus.REJECTED, principal, "CONSENT_REJECTED",
                "Consent rejected. Reason: " + request.getReason(), null);

        recordAuditLog(consent, principal, "Rejected consent for instance " + (instance != null ? instance.getName() : consent.getInstanceId()) + ". Reason: " + request.getReason());

        log.info("Consent {} rejected by user {}", consent.getConsentKey(), principal.getUsername());
        return mapToDto(consent, instance, principal);
    }

    @Override
    @Transactional
    public ConsentResponseDto revokeConsent(UserPrincipal principal, String consentKeyOrId, RevokeConsentRequest request) {
        validatePrincipal(principal);
        if (request == null || request.getReason() == null || request.getReason().isBlank()) {
            throw new BadRequestException("Revocation reason is required");
        }

        IntegrationConsent consent = resolveConsent(consentKeyOrId);
        IntegrationInstance instance = instanceRepository.findById(consent.getInstanceId()).orElse(null);

        validateActorCanManageConsent(principal, consent);

        if (consent.getStatus() == ConsentStatus.REVOKED) {
            log.info("Consent {} is already revoked", consent.getConsentKey());
            return mapToDto(consent, instance, principal);
        }

        ConsentStatus prevStatus = consent.getStatus();
        consent.setStatus(ConsentStatus.REVOKED);
        consent.setRevokedAt(LocalDateTime.now());
        consent.setRevokedByUserId(principal.getId());
        consent.setRevocationReason(request.getReason());

        // Coordinate provider-side revocation with Module 10
        if (request.isAttemptProviderRevocation() && instance != null) {
            try {
                Optional<IntegrationExternalAccount> extAccOpt = externalAccountRepository.findByInstanceId(instance.getId());
                if (extAccOpt.isPresent()) {
                    oauthService.disconnectExternalAccount(principal, instance.getId(), "Consent revoked: " + request.getReason());
                    consent.setRemoteRevocationStatus("REVOKED_AT_PROVIDER");
                    consent.setProviderAuthStatus(ProviderAuthStatus.REVOKED_AT_PROVIDER);
                } else {
                    consent.setRemoteRevocationStatus("NOT_APPLICABLE");
                }
            } catch (Exception ex) {
                log.warn("Remote provider token revocation failed for instance {}: {}", instance.getId(), ex.getMessage());
                consent.setRemoteRevocationStatus("FAILED_AT_PROVIDER");
                consent.setProviderAuthStatus(ProviderAuthStatus.FAILED_AT_PROVIDER);
            }
        } else {
            consent.setRemoteRevocationStatus("REVOKED_LOCALLY");
        }

        consent = consentRepository.save(consent);

        recordHistory(consent, prevStatus, ConsentStatus.REVOKED, principal, "CONSENT_REVOKED",
                "Consent revoked. Reason: " + request.getReason() + ". Provider outcome: " + consent.getRemoteRevocationStatus(),
                null);

        recordAuditLog(consent, principal, "Revoked consent for instance " + (instance != null ? instance.getName() : consent.getInstanceId()) + ". Remote outcome: " + consent.getRemoteRevocationStatus());

        log.info("Consent {} revoked by user {}", consent.getConsentKey(), principal.getUsername());
        return mapToDto(consent, instance, principal);
    }

    @Override
    @Transactional
    public ConsentResponseDto renewConsent(UserPrincipal principal, String consentKeyOrId, RenewConsentRequest request) {
        validatePrincipal(principal);
        IntegrationConsent consent = resolveConsent(consentKeyOrId);
        Long instanceId = consent.getInstanceId();
        IntegrationInstance instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));

        validateActorCanManageConsent(principal, consent);

        ConsentStatus prevStatus = consent.getStatus();
        int days = request != null && request.getExpiresInDays() != null && request.getExpiresInDays() > 0 ? request.getExpiresInDays() : 365;
        consent.setExpiresAt(LocalDateTime.now().plusDays(days));

        // If new or expanded scopes are requested, consent MUST re-enter PENDING state for review!
        if (request != null && request.getRequestedScopes() != null && !request.getRequestedScopes().isEmpty()) {
            Set<String> newScopes = request.getRequestedScopes().stream().map(String::trim).collect(Collectors.toSet());
            consent.setRequestedScopes(String.join(",", newScopes));
            consent.setStatus(ConsentStatus.PENDING);
            consent.setGrantedScopes(null); // Clear until re-approved
            consent.setApprovedAt(null);
            consent.setApprovedByUserId(null);
            consent.setProviderAuthStatus(ProviderAuthStatus.PENDING_VERIFICATION);

            recordHistory(consent, prevStatus, ConsentStatus.PENDING, principal, "CONSENT_RENEWAL_EXPANSION",
                    "Requested renewed consent with updated scopes: " + consent.getRequestedScopes() + (request.getReason() != null ? ". Reason: " + request.getReason() : ""),
                    null);
        } else {
            // Extension of existing valid approval
            consent.setStatus(ConsentStatus.APPROVED);
            recordHistory(consent, prevStatus, ConsentStatus.APPROVED, principal, "CONSENT_RENEWED",
                    "Consent validity renewed until " + consent.getExpiresAt() + (request != null && request.getReason() != null ? ". Reason: " + request.getReason() : ""),
                    consent.getGrantedScopes());
        }

        consent = consentRepository.save(consent);

        recordAuditLog(consent, principal, "Renewed consent for instance " + instance.getName() + " new status: " + consent.getStatus());

        return mapToDto(consent, instance, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConsentHistoryDto> getConsentHistory(UserPrincipal principal, String consentKeyOrId) {
        validatePrincipal(principal);
        IntegrationConsent consent = resolveConsent(consentKeyOrId);
        validateActorCanViewConsent(principal, consent);

        List<IntegrationConsentHistory> historyList = historyRepository.findByConsentIdOrderByTimestampDesc(consent.getId());
        return historyList.stream()
                .map(h -> ConsentHistoryDto.builder()
                        .id(h.getId())
                        .consentId(h.getConsentId())
                        .instanceId(h.getInstanceId())
                        .previousStatus(h.getPreviousStatus())
                        .newStatus(h.getNewStatus())
                        .actorId(h.getActorId())
                        .actorEmail(h.getActorEmail())
                        .action(h.getAction())
                        .details(h.getDetails())
                        .grantedScopesSnapshot(h.getGrantedScopesSnapshot())
                        .timestamp(h.getTimestamp())
                        .build())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ConsentStatusEvaluationDto evaluateInstanceConsent(UserPrincipal principal, Long instanceId) {
        validatePrincipal(principal);
        IntegrationInstance instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));

        validateActorCanViewInstance(principal, instance);

        List<IntegrationConsent> activeApproved = consentRepository.findActiveApprovedByInstanceId(instanceId, LocalDateTime.now());
        List<IntegrationConsent> pending = consentRepository.findPendingByInstanceId(instanceId);

        if (activeApproved.isEmpty()) {
            boolean hasPending = !pending.isEmpty();
            String denialReason = hasPending ? "Consent request is pending administrative approval" : "No active approved consent record found for integration instance";
            return ConsentStatusEvaluationDto.builder()
                    .instanceId(instanceId)
                    .authorized(false)
                    .status(hasPending ? ConsentStatus.PENDING : ConsentStatus.REJECTED)
                    .effectiveScopes(Collections.emptySet())
                    .hasPendingRequest(hasPending)
                    .denialReason(denialReason)
                    .build();
        }

        IntegrationConsent active = activeApproved.get(0);
        Set<String> approvedScopes = active.getGrantedScopesSet();

        // Cross-reference with external provider account if OAuth
        Optional<IntegrationExternalAccount> extAccOpt = externalAccountRepository.findByInstanceId(instanceId);
        Set<String> effectiveScopes = new HashSet<>(approvedScopes);
        ProviderAuthStatus providerStatus = active.getProviderAuthStatus();

        if (extAccOpt.isPresent()) {
            String grantedAtProvider = extAccOpt.get().getGrantedScopes();
            if (grantedAtProvider != null && !grantedAtProvider.isBlank()) {
                Set<String> providerScopes = Arrays.stream(grantedAtProvider.split("[,\\s]+"))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .collect(Collectors.toSet());
                // Effective scopes is intersection of approved scopes and provider granted scopes
                effectiveScopes.retainAll(providerScopes);
                providerStatus = ProviderAuthStatus.VERIFIED;
            }
        }

        return ConsentStatusEvaluationDto.builder()
                .instanceId(instanceId)
                .authorized(true)
                .status(ConsentStatus.APPROVED)
                .effectiveScopes(effectiveScopes)
                .hasPendingRequest(!pending.isEmpty())
                .consentKey(active.getConsentKey())
                .expiresAt(active.getExpiresAt())
                .providerAuthStatus(providerStatus)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasEffectiveScope(Long instanceId, String requiredScope) {
        if (instanceId == null || requiredScope == null || requiredScope.isBlank()) {
            return false;
        }
        List<IntegrationConsent> activeApproved = consentRepository.findActiveApprovedByInstanceId(instanceId, LocalDateTime.now());
        if (activeApproved.isEmpty()) {
            return false;
        }
        IntegrationConsent active = activeApproved.get(0);
        return active.getGrantedScopesSet().contains(requiredScope.trim());
    }

    @Override
    @Transactional
    public int sweepExpiredConsents() {
        LocalDateTime now = LocalDateTime.now();
        List<IntegrationConsent> expiredList = consentRepository.findByStatusAndExpiresAtBefore(ConsentStatus.APPROVED, now);
        int count = 0;
        for (IntegrationConsent c : expiredList) {
            c.setStatus(ConsentStatus.EXPIRED);
            consentRepository.save(c);

            recordHistory(c, ConsentStatus.APPROVED, ConsentStatus.EXPIRED, null, "CONSENT_EXPIRED_SWEEP",
                    "Consent exceeded validity duration and transitioned to EXPIRED automatically", null);
            count++;
        }
        if (count > 0) {
            log.info("Consent expiration sweep transitioned {} records to EXPIRED", count);
        }
        return count;
    }

    private IntegrationConsent resolveConsent(String consentKeyOrId) {
        if (consentKeyOrId == null || consentKeyOrId.isBlank()) {
            throw new BadRequestException("Consent identifier is required");
        }
        if (consentKeyOrId.startsWith("csnt_")) {
            return consentRepository.findByConsentKey(consentKeyOrId)
                    .orElseThrow(() -> new ResourceNotFoundException("Consent record not found: " + consentKeyOrId));
        }
        try {
            Long id = Long.parseLong(consentKeyOrId);
            return consentRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Consent record not found: " + id));
        } catch (NumberFormatException e) {
            return consentRepository.findByConsentKey(consentKeyOrId)
                    .orElseThrow(() -> new ResourceNotFoundException("Consent record not found: " + consentKeyOrId));
        }
    }

    private void validateActorCanViewInstance(UserPrincipal principal, IntegrationInstance instance) {
        if (isPlatformAdmin(principal)) return;

        if (instance.getScope() == IntegrationScope.PLATFORM || instance.getScope() == IntegrationScope.SYSTEM) {
            throw new AccessDeniedException("Access denied: Not authorized for PLATFORM/SYSTEM scope");
        }

        if (instance.getScope() == IntegrationScope.COMPANY) {
            if (!authorizationService.canAccessScope(principal, IntegrationScope.COMPANY, instance.getCompanyId())) {
                throw new AccessDeniedException("Access denied: Not an active member of company " + instance.getCompanyId());
            }
            return;
        }

        if (instance.getScope() == IntegrationScope.PERSONAL_USER) {
            if (!principal.getId().equals(instance.getUserId())) {
                throw new AccessDeniedException("Access denied: Personal integration belongs to another user");
            }
        }
    }

    private void validateActorCanViewConsent(UserPrincipal principal, IntegrationConsent consent) {
        if (isPlatformAdmin(principal)) return;

        if (consent.getScope() == IntegrationScope.PLATFORM || consent.getScope() == IntegrationScope.SYSTEM) {
            throw new AccessDeniedException("Access denied: Not authorized for PLATFORM/SYSTEM scope");
        }

        if (consent.getScope() == IntegrationScope.COMPANY) {
            if (!authorizationService.canAccessScope(principal, IntegrationScope.COMPANY, consent.getCompanyId())) {
                throw new AccessDeniedException("Access denied: Not an active member of company " + consent.getCompanyId());
            }
            return;
        }

        if (consent.getScope() == IntegrationScope.PERSONAL_USER) {
            if (!principal.getId().equals(consent.getUserId()) && !principal.getId().equals(consent.getRequestingUserId())) {
                throw new AccessDeniedException("Access denied: Personal consent belongs to another user");
            }
        }
    }

    private void validateActorCanManageConsent(UserPrincipal principal, IntegrationConsent consent) {
        if (isPlatformAdmin(principal)) return;

        if (consent.getScope() == IntegrationScope.PLATFORM || consent.getScope() == IntegrationScope.SYSTEM) {
            throw new AccessDeniedException("Only Platform Administrators can manage PLATFORM/SYSTEM consents");
        }

        if (consent.getScope() == IntegrationScope.COMPANY) {
            Optional<CompanyMember> memberOpt = companyMemberRepository.findByUserIdAndCompanyId(principal.getId(), consent.getCompanyId());
            if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
                throw new AccessDeniedException("Access denied: Not an active member of company " + consent.getCompanyId());
            }
            CompanyRole role = memberOpt.get().getRole();
            if (role != CompanyRole.COMPANY_OWNER && role != CompanyRole.COMPANY_ADMIN) {
                throw new AccessDeniedException("Only Company Owners and Company Admins can approve or revoke company integration consents");
            }
            return;
        }

        if (consent.getScope() == IntegrationScope.PERSONAL_USER) {
            if (!principal.getId().equals(consent.getUserId())) {
                throw new AccessDeniedException("Only the owner can approve or revoke personal integration consent");
            }
        }
    }

    private boolean canActorManageConsent(UserPrincipal principal, IntegrationConsent consent) {
        try {
            validateActorCanManageConsent(principal, consent);
            return true;
        } catch (AccessDeniedException e) {
            return false;
        }
    }

    private ConsentResponseDto mapToDto(IntegrationConsent consent, IntegrationInstance instance, UserPrincipal principal) {
        String instanceName = instance != null ? instance.getName() : "Instance #" + consent.getInstanceId();
        String requestingUserName = userRepository.findById(consent.getRequestingUserId())
                .map(User::getName)
                .orElse("User #" + consent.getRequestingUserId());

        String approvedByUserName = consent.getApprovedByUserId() != null
                ? userRepository.findById(consent.getApprovedByUserId()).map(User::getName).orElse("User #" + consent.getApprovedByUserId())
                : null;

        return ConsentResponseDto.builder()
                .id(consent.getId())
                .consentKey(consent.getConsentKey())
                .instanceId(consent.getInstanceId())
                .instanceName(instanceName)
                .providerId(consent.getProviderId())
                .scope(consent.getScope())
                .companyId(consent.getCompanyId())
                .userId(consent.getUserId())
                .requestingUserId(consent.getRequestingUserId())
                .requestingUserName(requestingUserName)
                .requestedScopes(consent.getRequestedScopesSet())
                .grantedScopes(consent.getGrantedScopesSet())
                .status(consent.getStatus())
                .accessPurpose(consent.getAccessPurpose())
                .disclosureVersion(consent.getDisclosureVersion())
                .authorizationMethod(consent.getAuthorizationMethod())
                .providerAuthStatus(consent.getProviderAuthStatus())
                .approvedAt(consent.getApprovedAt())
                .approvedByUserId(consent.getApprovedByUserId())
                .approvedByUserName(approvedByUserName)
                .rejectedAt(consent.getRejectedAt())
                .rejectedByUserId(consent.getRejectedByUserId())
                .rejectionReason(consent.getRejectionReason())
                .expiresAt(consent.getExpiresAt())
                .isExpired(consent.isExpired())
                .revokedAt(consent.getRevokedAt())
                .revokedByUserId(consent.getRevokedByUserId())
                .revocationReason(consent.getRevocationReason())
                .remoteRevocationStatus(consent.getRemoteRevocationStatus())
                .createdAt(consent.getCreatedAt())
                .updatedAt(consent.getUpdatedAt())
                .canManage(canActorManageConsent(principal, consent))
                .build();
    }

    private void recordHistory(
            IntegrationConsent consent,
            ConsentStatus previousStatus,
            ConsentStatus newStatus,
            UserPrincipal principal,
            String action,
            String details,
            String scopesSnapshot) {

        try {
            IntegrationConsentHistory entry = IntegrationConsentHistory.builder()
                    .consentId(consent.getId())
                    .instanceId(consent.getInstanceId())
                    .previousStatus(previousStatus)
                    .newStatus(newStatus)
                    .actorId(principal != null ? principal.getId() : 0L)
                    .actorEmail(principal != null ? principal.getEmail() : "system@hyrrapp.internal")
                    .action(action)
                    .details(details)
                    .grantedScopesSnapshot(scopesSnapshot)
                    .build();
            historyRepository.save(entry);
        } catch (Exception ex) {
            log.error("Failed to record consent history: {}", ex.getMessage());
        }
    }

    private void recordAuditLog(IntegrationConsent consent, UserPrincipal principal, String details) {
        try {
            IntegrationActivityLog logEntry = IntegrationActivityLog.builder()
                    .instanceId(consent.getInstanceId())
                    .providerId(consent.getProviderId())
                    .eventType(IntegrationActivityType.STATUS_CHANGED)
                    .previousStatus(IntegrationLifecycleState.CONNECTED)
                    .newStatus(IntegrationLifecycleState.CONNECTED)
                    .performedBy(principal != null ? principal.getUsername() : "SYSTEM")
                    .userRole(principal != null && principal.getRole() != null ? principal.getRole().name() : "USER")
                    .scope(consent.getScope())
                    .details(details)
                    .build();
            activityLogRepository.save(logEntry);
        } catch (Exception ex) {
            log.error("Failed to record activity log: {}", ex.getMessage());
        }
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        if (principal == null) return false;
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN) {
            return true;
        }
        if (principal.getAuthorities() != null) {
            return principal.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));
        }
        return false;
    }

    private void validatePrincipal(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to access consent management");
        }
    }
}
