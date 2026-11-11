package com.hyrrapp.modules.referral.superadmin.killswitch.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.exception.ReferralConflictException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.superadmin.killswitch.dto.*;
import com.hyrrapp.modules.referral.superadmin.killswitch.entity.ReferralEmergencyControlAuditEntity;
import com.hyrrapp.modules.referral.superadmin.killswitch.entity.ReferralEmergencyControlEntity;
import com.hyrrapp.modules.referral.superadmin.killswitch.exception.ReferralEmergencySuspensionException;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlAction;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlScope;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
import com.hyrrapp.modules.referral.superadmin.killswitch.repository.ReferralEmergencyControlAuditRepository;
import com.hyrrapp.modules.referral.superadmin.killswitch.repository.ReferralEmergencyControlRepository;
import com.hyrrapp.modules.referral.superadmin.killswitch.service.ReferralEmergencyControlService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralEmergencyControlServiceImpl implements ReferralEmergencyControlService {

    private final ReferralEmergencyControlRepository controlRepository;
    private final ReferralEmergencyControlAuditRepository auditRepository;
    private final ReferralCampaignRepository campaignRepository;

    // Fast-path in-memory state cache for sub-millisecond hot-path assertions
    private final Map<String, ReferralEmergencyControlEntity> activeControlsCache = new ConcurrentHashMap<>();
    private volatile boolean cachedGlobalSuspension = false;

    @PostConstruct
    public void init() {
        seedDefaultControlsOnStartup();
        refreshActiveControlsCache();
    }

    @Transactional
    public void seedDefaultControlsOnStartup() {
        try {
            List<ReferralEmergencyControlEntity> list = controlRepository.findAll();
            Set<ReferralEmergencyControlType> presentTypes = list.stream()
                    .filter(c -> c.getScope() == EmergencyControlScope.GLOBAL)
                    .map(ReferralEmergencyControlEntity::getControlType)
                    .collect(Collectors.toSet());

            for (ReferralEmergencyControlType type : ReferralEmergencyControlType.values()) {
                if (!presentTypes.contains(type)) {
                    ReferralEmergencyControlEntity defaultEntity = ReferralEmergencyControlEntity.builder()
                            .controlType(type)
                            .scope(EmergencyControlScope.GLOBAL)
                            .targetCampaignId(null)
                            .active(false)
                            .reason("Default platform configuration")
                            .build();
                    controlRepository.save(defaultEntity);
                    log.info("[ReferralEmergencyControl] Seeded default global control: {}", type);
                }
            }
        } catch (Exception e) {
            log.warn("[ReferralEmergencyControl] Could not seed default emergency controls on startup: {}", e.getMessage());
        }
    }

    private synchronized void refreshActiveControlsCache() {
        try {
            List<ReferralEmergencyControlEntity> activeEntities = controlRepository.findByActiveTrue();
            activeControlsCache.clear();
            boolean globalActive = false;

            for (ReferralEmergencyControlEntity c : activeEntities) {
                String cacheKey = buildCacheKey(c.getControlType(), c.getScope(), c.getTargetCampaignId());
                activeControlsCache.put(cacheKey, c);
                if (c.getControlType() == ReferralEmergencyControlType.GLOBAL_REFERRAL_SUSPENSION) {
                    globalActive = true;
                }
            }
            this.cachedGlobalSuspension = globalActive;
            log.debug("Refreshed emergency controls cache: {} active controls, globalSuspension={}",
                    activeControlsCache.size(), cachedGlobalSuspension);
        } catch (Exception ex) {
            log.warn("Failed to warm emergency controls cache during initialization: {}", ex.getMessage());
        }
    }

    private String buildCacheKey(ReferralEmergencyControlType type, EmergencyControlScope scope, Long campaignId) {
        return type.name() + ":" + scope.name() + ":" + (campaignId != null ? campaignId : "ALL");
    }

    // =========================================================================
    // 1. DASHBOARD & STATUS QUERIES
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public EmergencyControlsSummaryDto getControlsSummary() {
        List<ReferralEmergencyControlEntity> allControls = getAllOrSeedDefaultControls();
        List<EmergencyControlStatusDto> activeList = allControls.stream()
                .filter(ReferralEmergencyControlEntity::isActive)
                .map(this::toStatusDto)
                .collect(Collectors.toList());

        boolean isGlobalSuspension = activeList.stream()
                .anyMatch(c -> c.getControlType() == ReferralEmergencyControlType.GLOBAL_REFERRAL_SUSPENSION);

        int globalCount = (int) activeList.stream().filter(c -> c.getScope() == EmergencyControlScope.GLOBAL).count();
        int campaignCount = (int) activeList.stream().filter(c -> c.getScope() == EmergencyControlScope.CAMPAIGN_SPECIFIC).count();

        Map<String, Boolean> statusByType = new LinkedHashMap<>();
        for (ReferralEmergencyControlType type : ReferralEmergencyControlType.values()) {
            boolean active = activeList.stream().anyMatch(c -> c.getControlType() == type && c.getScope() == EmergencyControlScope.GLOBAL);
            statusByType.put(type.name(), active);
        }

        return EmergencyControlsSummaryDto.builder()
                .globalSuspensionActive(isGlobalSuspension)
                .totalControlsConfigured(allControls.size())
                .totalActiveControls(activeList.size())
                .globalControlsActive(globalCount)
                .campaignSpecificControlsActive(campaignCount)
                .activeControls(activeList)
                .statusByType(statusByType)
                .generatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EmergencyControlStatusDto> getAllControls() {
        return getAllOrSeedDefaultControls().stream()
                .map(this::toStatusDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public EmergencyControlStatusDto getControl(Long controlId) {
        ReferralEmergencyControlEntity entity = controlRepository.findById(controlId)
                .orElseThrow(() -> new ReferralNotFoundException("Emergency control not found with id: " + controlId));
        return toStatusDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public EmergencyControlImpactDto previewImpact(
            ReferralEmergencyControlType controlType,
            EmergencyControlScope scope,
            Long targetCampaignId
    ) {
        if (controlType == null) {
            throw new ReferralValidationException("Control type is required to preview operational impact.");
        }

        String campaignTitle = null;
        if (scope == EmergencyControlScope.CAMPAIGN_SPECIFIC && targetCampaignId != null) {
            campaignTitle = campaignRepository.findById(targetCampaignId)
                    .map(ReferralCampaignEntity::getName)
                    .orElse("Campaign #" + targetCampaignId);
        }

        return buildImpactDto(controlType, scope, targetCampaignId, campaignTitle);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EmergencyControlAuditDto> getControlAuditHistory(Pageable pageable) {
        return auditRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(this::toAuditDto);
    }

    // =========================================================================
    // 2. PRIVILEGED ADMINISTRATIVE ACTIONS
    // =========================================================================

    @Override
    @Transactional
    public EmergencyControlStatusDto activateControl(
            ActivateEmergencyControlRequest request,
            Authentication authentication
    ) {
        if (request == null) {
            throw new ReferralValidationException("Activation request cannot be null.");
        }
        if (request.getControlType() == null) {
            throw new ReferralValidationException("Control type is required for activation.");
        }
        if (request.getReason() == null || request.getReason().trim().length() < 5) {
            throw new ReferralValidationException("A detailed activation reason (at least 5 characters) is required for operational audit.");
        }

        EmergencyControlScope scope = request.getScope() != null ? request.getScope() : EmergencyControlScope.GLOBAL;
        Long targetCampaignId = null;
        String campaignTitle = null;

        if (scope == EmergencyControlScope.CAMPAIGN_SPECIFIC) {
            targetCampaignId = request.getTargetCampaignId();
            if (targetCampaignId == null) {
                throw new ReferralValidationException("Target campaign ID is required when activating a campaign-specific kill switch.");
            }
            final Long lookupCampaignId = targetCampaignId;
            ReferralCampaignEntity campaign = campaignRepository.findById(lookupCampaignId)
                    .orElseThrow(() -> new ReferralNotFoundException("Campaign not found for ID: " + lookupCampaignId));
            campaignTitle = campaign.getName();
        }

        UserPrincipal principal = extractPrincipal(authentication);
        Long userId = principal != null ? principal.getId() : null;
        String userEmail = principal != null ? principal.getEmail() : "superadmin@hyrrapp.com";
        LocalDateTime now = LocalDateTime.now();

        // Retrieve existing or create new control entity
        Optional<ReferralEmergencyControlEntity> existingOpt = controlRepository
                .findByControlTypeAndScopeAndTargetCampaignId(request.getControlType(), scope, targetCampaignId);

        ReferralEmergencyControlEntity control;
        boolean wasActive = false;

        if (existingOpt.isPresent()) {
            control = existingOpt.get();
            wasActive = control.isActive();
            control.setActive(true);
            control.setReason(request.getReason().trim());
            control.setIncidentReference(request.getIncidentReference());
            control.setActivatedByUserId(userId);
            control.setActivatedByEmail(userEmail);
            control.setActivatedAt(now);
            control.setDeactivatedByUserId(null);
            control.setDeactivatedByEmail(null);
            control.setDeactivatedAt(null);
        } else {
            control = ReferralEmergencyControlEntity.builder()
                    .controlType(request.getControlType())
                    .scope(scope)
                    .targetCampaignId(targetCampaignId)
                    .targetCampaignTitle(campaignTitle)
                    .active(true)
                    .reason(request.getReason().trim())
                    .incidentReference(request.getIncidentReference())
                    .activatedByUserId(userId)
                    .activatedByEmail(userEmail)
                    .activatedAt(now)
                    .build();
        }

        ReferralEmergencyControlEntity saved = controlRepository.save(control);

        // Append to immutable audit log
        ReferralEmergencyControlAuditEntity audit = ReferralEmergencyControlAuditEntity.builder()
                .controlId(saved.getId())
                .controlType(saved.getControlType())
                .scope(saved.getScope())
                .targetCampaignId(saved.getTargetCampaignId())
                .action(EmergencyControlAction.ACTIVATED)
                .reason(saved.getReason())
                .incidentReference(saved.getIncidentReference())
                .operatorUserId(userId)
                .operatorEmail(userEmail)
                .previousStateActive(wasActive)
                .newStateActive(true)
                .build();
        auditRepository.save(audit);

        // Invalidate and refresh cache
        refreshActiveControlsCache();

        log.warn("EMERGENCY KILL SWITCH ACTIVATED: type={} scope={} campaignId={} incident={} operator={}",
                saved.getControlType(), saved.getScope(), saved.getTargetCampaignId(), saved.getIncidentReference(), userEmail);

        return toStatusDto(saved);
    }

    @Override
    @Transactional
    public EmergencyControlStatusDto deactivateControl(
            Long controlId,
            DeactivateEmergencyControlRequest request,
            Authentication authentication
    ) {
        if (controlId == null) {
            throw new ReferralValidationException("Control ID is required for deactivation.");
        }
        if (request == null || request.getReason() == null || request.getReason().trim().length() < 5) {
            throw new ReferralValidationException("A detailed deactivation reason (at least 5 characters) is required for governance audit.");
        }

        ReferralEmergencyControlEntity control = controlRepository.findById(controlId)
                .orElseThrow(() -> new ReferralNotFoundException("Emergency control not found with id: " + controlId));

        // Optimistic concurrency check
        if (request.getExpectedVersion() != null && !request.getExpectedVersion().equals(control.getVersion())) {
            throw new ReferralConflictException(
                    "Emergency control state was concurrently modified by another administrator. Please refresh before deactivating."
            );
        }

        boolean wasActive = control.isActive();
        if (!wasActive) {
            log.info("Control id={} is already inactive. No state modification required.", controlId);
            return toStatusDto(control);
        }

        UserPrincipal principal = extractPrincipal(authentication);
        Long userId = principal != null ? principal.getId() : null;
        String userEmail = principal != null ? principal.getEmail() : "superadmin@hyrrapp.com";
        LocalDateTime now = LocalDateTime.now();

        control.setActive(false);
        control.setReason(request.getReason().trim());
        control.setIncidentReference(request.getIncidentReference() != null ? request.getIncidentReference() : control.getIncidentReference());
        control.setDeactivatedByUserId(userId);
        control.setDeactivatedByEmail(userEmail);
        control.setDeactivatedAt(now);

        ReferralEmergencyControlEntity saved = controlRepository.save(control);

        // Append to immutable audit log
        ReferralEmergencyControlAuditEntity audit = ReferralEmergencyControlAuditEntity.builder()
                .controlId(saved.getId())
                .controlType(saved.getControlType())
                .scope(saved.getScope())
                .targetCampaignId(saved.getTargetCampaignId())
                .action(EmergencyControlAction.DEACTIVATED)
                .reason(request.getReason().trim())
                .incidentReference(control.getIncidentReference())
                .operatorUserId(userId)
                .operatorEmail(userEmail)
                .previousStateActive(true)
                .newStateActive(false)
                .build();
        auditRepository.save(audit);

        // Invalidate and refresh cache
        refreshActiveControlsCache();

        log.info("EMERGENCY KILL SWITCH DEACTIVATED: type={} scope={} campaignId={} incident={} operator={}",
                saved.getControlType(), saved.getScope(), saved.getTargetCampaignId(), saved.getIncidentReference(), userEmail);

        return toStatusDto(saved);
    }

    // =========================================================================
    // 3. AUTHORITATIVE BUSINESS ENFORCEMENT & GUARDS
    // =========================================================================

    @Override
    public void assertOperationAllowed(ReferralEmergencyControlType operationType, Long campaignId) {
        if (isOperationSuspended(operationType, campaignId)) {
            // Find active control detail for exact diagnostic error messaging
            ReferralEmergencyControlEntity activeCtrl = findActiveInterception(operationType, campaignId);
            String incident = activeCtrl != null ? activeCtrl.getIncidentReference() : "EMERGENCY_KILLSWITCH";
            String reason = activeCtrl != null ? activeCtrl.getReason() : "Operation temporarily disabled by platform administration";
            EmergencyControlScope scope = activeCtrl != null ? activeCtrl.getScope() : EmergencyControlScope.GLOBAL;

            throw new ReferralEmergencySuspensionException(
                    operationType,
                    scope,
                    campaignId,
                    incident,
                    reason
            );
        }
    }

    @Override
    public boolean isOperationSuspended(ReferralEmergencyControlType operationType, Long campaignId) {
        if (cachedGlobalSuspension) {
            return true;
        }

        // Check global scope for this operation
        String globalKey = buildCacheKey(operationType, EmergencyControlScope.GLOBAL, null);
        if (activeControlsCache.containsKey(globalKey)) {
            return true;
        }

        // Check campaign-specific scope if campaignId provided
        if (campaignId != null) {
            String campaignKey = buildCacheKey(operationType, EmergencyControlScope.CAMPAIGN_SPECIFIC, campaignId);
            if (activeControlsCache.containsKey(campaignKey)) {
                return true;
            }
        }

        return false;
    }

    @Override
    public boolean isGlobalSuspensionActive() {
        return cachedGlobalSuspension;
    }

    @Override
    public boolean isSubmissionsSuspended(Long campaignId) {
        return isOperationSuspended(ReferralEmergencyControlType.NEW_REFERRAL_SUBMISSIONS, campaignId);
    }

    @Override
    public boolean isQualificationSuspended() {
        return isOperationSuspended(ReferralEmergencyControlType.REWARD_QUALIFICATION, null);
    }

    @Override
    public boolean isCreditIssuanceSuspended() {
        return isOperationSuspended(ReferralEmergencyControlType.CREDIT_ISSUANCE, null);
    }

    @Override
    public boolean isBackgroundProcessingSuspended() {
        return isOperationSuspended(ReferralEmergencyControlType.BACKGROUND_PROCESSING, null);
    }

    private ReferralEmergencyControlEntity findActiveInterception(ReferralEmergencyControlType type, Long campaignId) {
        if (cachedGlobalSuspension) {
            String globalCircuitKey = buildCacheKey(ReferralEmergencyControlType.GLOBAL_REFERRAL_SUSPENSION, EmergencyControlScope.GLOBAL, null);
            if (activeControlsCache.containsKey(globalCircuitKey)) {
                return activeControlsCache.get(globalCircuitKey);
            }
        }
        String globalKey = buildCacheKey(type, EmergencyControlScope.GLOBAL, null);
        if (activeControlsCache.containsKey(globalKey)) {
            return activeControlsCache.get(globalKey);
        }
        if (campaignId != null) {
            String campKey = buildCacheKey(type, EmergencyControlScope.CAMPAIGN_SPECIFIC, campaignId);
            if (activeControlsCache.containsKey(campKey)) {
                return activeControlsCache.get(campKey);
            }
        }
        return null;
    }

    // =========================================================================
    // HELPER METHODS & MAPPERS
    // =========================================================================

    private List<ReferralEmergencyControlEntity> getAllOrSeedDefaultControls() {
        List<ReferralEmergencyControlEntity> list = new ArrayList<>(controlRepository.findAll());
        Set<ReferralEmergencyControlType> presentTypes = list.stream()
                .filter(c -> c.getScope() == EmergencyControlScope.GLOBAL)
                .map(ReferralEmergencyControlEntity::getControlType)
                .collect(Collectors.toSet());

        boolean seededAny = false;
        long virtualIdCounter = -1L;
        for (ReferralEmergencyControlType type : ReferralEmergencyControlType.values()) {
            if (!presentTypes.contains(type)) {
                ReferralEmergencyControlEntity defaultEntity = ReferralEmergencyControlEntity.builder()
                        .id(virtualIdCounter--)
                        .controlType(type)
                        .scope(EmergencyControlScope.GLOBAL)
                        .targetCampaignId(null)
                        .active(false)
                        .reason("Default platform configuration")
                        .build();
                try {
                    ReferralEmergencyControlEntity saved = controlRepository.save(defaultEntity);
                    list.add(saved);
                    seededAny = true;
                } catch (Exception e) {
                    log.debug("Skipped saving default emergency control inside read transaction: {}", e.getMessage());
                    list.add(defaultEntity);
                }
            }
        }

        if (seededAny) {
            try {
                list = controlRepository.findAll();
            } catch (Exception ignored) {
            }
        }
        return list;
    }

    private EmergencyControlStatusDto toStatusDto(ReferralEmergencyControlEntity entity) {
        EmergencyControlImpactDto impact = buildImpactDto(
                entity.getControlType(),
                entity.getScope(),
                entity.getTargetCampaignId(),
                entity.getTargetCampaignTitle()
        );

        return EmergencyControlStatusDto.builder()
                .id(entity.getId())
                .controlType(entity.getControlType())
                .displayName(entity.getControlType().getDisplayName())
                .description(entity.getControlType().getDescription())
                .scope(entity.getScope())
                .targetCampaignId(entity.getTargetCampaignId())
                .targetCampaignTitle(entity.getTargetCampaignTitle())
                .active(entity.isActive())
                .reason(entity.getReason())
                .incidentReference(entity.getIncidentReference())
                .activatedByEmail(entity.getActivatedByEmail())
                .activatedAt(entity.getActivatedAt())
                .deactivatedByEmail(entity.getDeactivatedByEmail())
                .deactivatedAt(entity.getDeactivatedAt())
                .version(entity.getVersion())
                .blockedOperations(impact.getBlockedOperations())
                .allowedOperations(impact.getPreservedOperations())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private EmergencyControlAuditDto toAuditDto(ReferralEmergencyControlAuditEntity a) {
        return EmergencyControlAuditDto.builder()
                .id(a.getId())
                .controlId(a.getControlId())
                .controlType(a.getControlType())
                .scope(a.getScope())
                .targetCampaignId(a.getTargetCampaignId())
                .action(a.getAction())
                .reason(a.getReason())
                .incidentReference(a.getIncidentReference())
                .operatorUserId(a.getOperatorUserId())
                .operatorEmail(a.getOperatorEmail())
                .previousStateActive(a.getPreviousStateActive())
                .newStateActive(a.getNewStateActive())
                .createdAt(a.getCreatedAt())
                .build();
    }

    private EmergencyControlImpactDto buildImpactDto(
            ReferralEmergencyControlType type,
            EmergencyControlScope scope,
            Long campaignId,
            String campaignTitle
    ) {
        List<String> blocked = new ArrayList<>();
        List<String> preserved = new ArrayList<>();
        String severity = "HIGH";
        String guidance = "Platform emergency control mechanism.";

        switch (type) {
            case GLOBAL_REFERRAL_SUSPENSION -> {
                severity = "CRITICAL";
                blocked.addAll(List.of(
                        "New candidate referral submissions",
                        "Referral campaign discovery & link generation",
                        "Referral reward qualification decisions",
                        "Hirr Credits award issuance",
                        "Scheduled background sweeps (maturation, expiration)"
                ));
                preserved.addAll(List.of(
                        "Candidate wallet balance inspection (read-only)",
                        "Immutable credit transaction ledger statement review",
                        "Existing Hirr Credits subscription & add-on redemptions",
                        "Standard job application processing (unreferred)"
                ));
                guidance = "Emergency master circuit breaker. Halts all active referral pipelines immediately across all tenants.";
            }
            case NEW_REFERRAL_SUBMISSIONS -> {
                severity = "HIGH";
                blocked.add(scope == EmergencyControlScope.CAMPAIGN_SPECIFIC
                        ? "New submissions for campaign #" + campaignId
                        : "All new candidate referral submissions platform-wide");
                preserved.addAll(List.of(
                        "Existing in-flight referral progress & lifecycle review",
                        "Campaign browsing and sharing",
                        "Reward qualification for already submitted candidates",
                        "Credit award issuance for already qualified candidates",
                        "Wallet balance queries & redemptions"
                ));
                guidance = "Blocks intake of new candidate referrals while leaving existing candidate pipelines and rewards operational.";
            }
            case CAMPAIGN_PARTICIPATION -> {
                severity = "MEDIUM";
                blocked.add(scope == EmergencyControlScope.CAMPAIGN_SPECIFIC
                        ? "Campaign #" + campaignId + " link distribution & sharing"
                        : "All candidate referral campaign discovery & sharing");
                preserved.addAll(List.of(
                        "Direct job applications",
                        "Existing referral processing",
                        "Reward issuance for established candidates",
                        "Wallet balance inspection & credit redemptions"
                ));
                guidance = "Suppresses candidate campaign discovery and prevents new tracking tokens from being issued.";
            }
            case REWARD_QUALIFICATION -> {
                severity = "HIGH";
                blocked.add("Interview micro-reward qualification & hiring outcome reward qualification decisions");
                preserved.addAll(List.of(
                        "Referral submissions and link distribution",
                        "Candidate interview scheduling & hiring workflows in ATS",
                        "Historical qualification records",
                        "Wallet balance inspection & credit redemptions"
                ));
                guidance = "Prevents new qualification events from being committed. ATS recruiting continues normally.";
            }
            case CREDIT_ISSUANCE -> {
                severity = "CRITICAL";
                blocked.addAll(List.of(
                        "Committing new Hirr Credits awards to candidate wallets",
                        "Direct credit ledger journal entries for rewards"
                ));
                preserved.addAll(List.of(
                        "Referral submissions & ATS hiring workflows",
                        "Candidate eligibility evaluations (held in staging)",
                        "User wallet balance queries (read-only)",
                        "Credit redemption for subscriptions and add-on plans"
                ));
                guidance = "Financial lock: strictly prevents new credit awards from posting to wallets. Ledger remains immutable.";
            }
            case BACKGROUND_PROCESSING -> {
                severity = "MEDIUM";
                blocked.addAll(List.of(
                        "Scheduled reward maturation batch jobs",
                        "Scheduled credit expiration batch runs",
                        "Asynchronous redemption recovery jobs"
                ));
                preserved.addAll(List.of(
                        "Synchronous referral submissions",
                        "Real-time candidate wallet queries",
                        "Direct credit awards and redemptions"
                ));
                guidance = "Pauses background scheduled workers safely without dropping queue records. Processing resumes upon deactivation.";
            }
        }

        return EmergencyControlImpactDto.builder()
                .controlType(type)
                .scope(scope)
                .targetCampaignId(campaignId)
                .targetCampaignTitle(campaignTitle)
                .impactSeverity(severity)
                .blockedOperations(blocked)
                .preservedOperations(preserved)
                .operationalGuidance(guidance)
                .build();
    }

    private UserPrincipal extractPrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            return p;
        }
        return null;
    }
}
