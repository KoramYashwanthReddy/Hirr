package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.company.dto.ReconciliationReportResponse;
import com.hyrrapp.modules.company.dto.VerificationSyncStatusResponse;
import com.hyrrapp.modules.company.entity.CompanyOnboarding;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.entity.CompanyVerificationSyncEvent;
import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import com.hyrrapp.modules.company.event.CompanyVerificationStatusChangedEvent;
import com.hyrrapp.modules.company.repository.CompanyOnboardingRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationSyncEventRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.company.metrics.VerificationMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
public class CompanyVerificationStatusSynchronizationService {

    private final CompanyVerificationCaseRepository caseRepository;
    private final CompanyRepository companyRepository;
    private final CompanyOnboardingRepository onboardingRepository;
    private final CompanyVerificationSyncEventRepository syncEventRepository;
    private final CacheInvalidationService cacheInvalidationService;
    private final DomainEventPublisher domainEventPublisher;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final VerificationMetrics verificationMetrics;

    @Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.superadmin.repository.JobPostingRepository> jobPostingRepositoryProvider;

    @Autowired
    public CompanyVerificationStatusSynchronizationService(
            CompanyVerificationCaseRepository caseRepository,
            CompanyRepository companyRepository,
            CompanyOnboardingRepository onboardingRepository,
            CompanyVerificationSyncEventRepository syncEventRepository,
            CacheInvalidationService cacheInvalidationService,
            DomainEventPublisher domainEventPublisher,
            ApplicationEventPublisher applicationEventPublisher,
            VerificationMetrics verificationMetrics) {
        this.caseRepository = caseRepository;
        this.companyRepository = companyRepository;
        this.onboardingRepository = onboardingRepository;
        this.syncEventRepository = syncEventRepository;
        this.cacheInvalidationService = cacheInvalidationService;
        this.domainEventPublisher = domainEventPublisher;
        this.applicationEventPublisher = applicationEventPublisher;
        this.verificationMetrics = verificationMetrics;
    }

    public CompanyVerificationStatusSynchronizationService(
            CompanyVerificationCaseRepository caseRepository,
            CompanyRepository companyRepository,
            CompanyOnboardingRepository onboardingRepository,
            CompanyVerificationSyncEventRepository syncEventRepository,
            CacheInvalidationService cacheInvalidationService,
            DomainEventPublisher domainEventPublisher,
            ApplicationEventPublisher applicationEventPublisher) {
        this(caseRepository, companyRepository, onboardingRepository, syncEventRepository,
                cacheInvalidationService, domainEventPublisher, applicationEventPublisher,
                new VerificationMetrics(new io.micrometer.core.instrument.simple.SimpleMeterRegistry()));
    }

    /**
     * Authoritatively synchronizes a verification case to a new status across all dependent entities and caches.
     */
    @Transactional
    public CompanyVerificationCase synchronizeStatus(CompanyVerificationCase vCase,
                                                    VerificationCaseStatus targetStatus,
                                                    String actorEmail,
                                                    String reason) {
        return synchronizeStatus(vCase, targetStatus, actorEmail, reason, Collections.emptyMap());
    }

    @Transactional
    public CompanyVerificationCase synchronizeStatus(CompanyVerificationCase vCase,
                                                    VerificationCaseStatus targetStatus,
                                                    String actorEmail,
                                                    String reason,
                                                    Map<String, Object> metadata) {
        if (vCase == null) {
            throw new BadRequestException("Verification case cannot be null for status synchronization.");
        }
        if (targetStatus == null) {
            throw new BadRequestException("Target status cannot be null.");
        }

        // 1. Validate State Transition
        VerificationCaseStatus previousStatus = vCase.getStatus();
        CompanyVerificationStatusValidator.validateTransition(previousStatus, targetStatus);

        log.info("Synchronizing verification case {} from {} to {} (Actor: {})",
                vCase.getCaseNumber(), previousStatus, targetStatus, actorEmail);

        // 2. Update Case Aggregate
        vCase.setStatus(targetStatus);
        vCase.setLastSyncedAt(LocalDateTime.now());
        vCase.setSyncStatus("SYNCED");

        if (targetStatus == VerificationCaseStatus.APPROVED) {
            vCase.setCompletedAt(LocalDateTime.now());
            vCase.setFinalDecisionAt(LocalDateTime.now());
            if (reason != null && !reason.isBlank()) {
                vCase.setDecisionReason(reason);
            }
        } else if (targetStatus == VerificationCaseStatus.REJECTED) {
            vCase.setCompletedAt(LocalDateTime.now());
            vCase.setFinalDecisionAt(LocalDateTime.now());
            if (reason != null && !reason.isBlank()) {
                vCase.setRejectionReason(reason);
                vCase.setDecisionReason(reason);
            }
        } else if (targetStatus == VerificationCaseStatus.CHANGES_REQUESTED) {
            vCase.setLastReviewedAt(LocalDateTime.now());
            if (reason != null && !reason.isBlank()) {
                vCase.setNotes("Changes requested: " + reason);
            }
        } else if (targetStatus == VerificationCaseStatus.UNDER_REVIEW) {
            vCase.setLastReviewedAt(LocalDateTime.now());
        }

        CompanyVerificationCase savedCase = caseRepository.saveAndFlush(vCase);
        Long currentVersion = savedCase.getVersion();

        // 3. Synchronize Company Entity
        Company company = savedCase.getCompany();
        if (company != null) {
            company = companyRepository.findById(company.getId()).orElse(company);
            company.setVerificationStatus(targetStatus.name());
            company.setVerification(targetStatus == VerificationCaseStatus.APPROVED ? "VERIFIED" : "UNVERIFIED");

            if (targetStatus == VerificationCaseStatus.APPROVED) {
                company.setStatus("ACTIVE");
            } else if (targetStatus == VerificationCaseStatus.REJECTED) {
                company.setStatus("REJECTED");
            } else if (targetStatus == VerificationCaseStatus.SUSPENDED) {
                company.setStatus("SUSPENDED");
            } else if (targetStatus == VerificationCaseStatus.CHANGES_REQUESTED) {
                company.setStatus("CHANGES_REQUESTED");
            } else if (company.getStatus() == null || "DRAFT".equalsIgnoreCase(company.getStatus())) {
                company.setStatus("PENDING");
            }
            companyRepository.saveAndFlush(company);

            if (targetStatus == VerificationCaseStatus.REJECTED || targetStatus == VerificationCaseStatus.SUSPENDED) {
                deactivateActiveJobPostings(company.getId());
            }
        }

        // 4. Synchronize Onboarding Record
        if (company != null) {
            onboardingRepository.findByCompanyId(company.getId()).ifPresent(onboarding -> {
                onboarding.setVerificationCompleted(targetStatus == VerificationCaseStatus.APPROVED);
                onboardingRepository.saveAndFlush(onboarding);
            });
        }

        // 5. Persist Sync Event
        String eventId = UUID.randomUUID().toString();
        String idempotencyKey = "SYNC-" + savedCase.getId() + "-v" + currentVersion + "-" + targetStatus.name();

        Optional<CompanyVerificationSyncEvent> existingSync = syncEventRepository.findByIdempotencyKey(idempotencyKey);
        if (existingSync.isEmpty()) {
            CompanyVerificationSyncEvent syncEvent = CompanyVerificationSyncEvent.builder()
                    .eventId(eventId)
                    .caseId(savedCase.getId())
                    .companyId(company != null ? company.getId() : -1L)
                    .fromStatus(previousStatus)
                    .toStatus(targetStatus)
                    .aggregateVersion(currentVersion)
                    .actorEmail(actorEmail)
                    .syncStatus("SUCCESS")
                    .details(reason)
                    .idempotencyKey(idempotencyKey)
                    .createdAt(LocalDateTime.now())
                    .build();
            syncEventRepository.save(syncEvent);
        }

        // 6. Publish Durable Outbox Domain Event
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("companyId", company != null ? company.getId() : null);
            payload.put("caseId", savedCase.getId());
            payload.put("caseNumber", savedCase.getCaseNumber());
            payload.put("previousStatus", previousStatus != null ? previousStatus.name() : null);
            payload.put("newStatus", targetStatus.name());
            payload.put("aggregateVersion", currentVersion);
            payload.put("actorEmail", actorEmail);
            payload.put("reason", reason != null ? reason : "");
            if (metadata != null) {
                payload.putAll(metadata);
            }

            DomainEvent domainEvent = DomainEvent.builder()
                    .eventId(eventId)
                    .eventType(EventType.COMPANY_VERIFICATION_STATUS_CHANGED)
                    .aggregateType("COMPANY_VERIFICATION")
                    .aggregateId(savedCase.getId())
                    .userId(savedCase.getOwnerUser() != null ? savedCase.getOwnerUser().getId() : null)
                    .occurredAt(LocalDateTime.now())
                    .availableAt(LocalDateTime.now())
                    .payload(payload)
                    .build();

            domainEventPublisher.publish(domainEvent);
        } catch (Exception ex) {
            log.error("Failed to publish outbox event for verification sync on case {}: {}", savedCase.getId(), ex.getMessage(), ex);
        }

        // 7. Invalidate Caches
        if (company != null) {
            cacheInvalidationService.invalidateCompanyVerification(company.getId());
            cacheInvalidationService.invalidateCompanyDashboard(company.getId());
        }
        if (savedCase.getOwnerUser() != null) {
            cacheInvalidationService.invalidateUserDashboard(savedCase.getOwnerUser().getId());
        }

        // 8. Publish Internal Spring Event
        CompanyVerificationStatusChangedEvent springEvent = CompanyVerificationStatusChangedEvent.builder()
                .eventId(eventId)
                .caseId(savedCase.getId())
                .caseNumber(savedCase.getCaseNumber())
                .companyId(company != null ? company.getId() : null)
                .companyName(company != null ? company.getName() : null)
                .fromStatus(previousStatus)
                .toStatus(targetStatus)
                .aggregateVersion(currentVersion)
                .actorEmail(actorEmail)
                .reason(reason)
                .occurredAt(LocalDateTime.now())
                .idempotencyKey(idempotencyKey)
                .build();
        applicationEventPublisher.publishEvent(springEvent);

        try {
            verificationMetrics.recordCaseTransition(
                    previousStatus != null ? previousStatus.name() : "NONE",
                    targetStatus.name(),
                    "SUCCESS"
            );
            if (targetStatus == VerificationCaseStatus.APPROVED) {
                verificationMetrics.recordCaseApproved();
            } else if (targetStatus == VerificationCaseStatus.REJECTED) {
                verificationMetrics.recordCaseRejected();
            } else if (targetStatus == VerificationCaseStatus.CHANGES_REQUESTED) {
                verificationMetrics.recordCaseCorrections();
            } else if (targetStatus == VerificationCaseStatus.SUBMITTED) {
                if (previousStatus == VerificationCaseStatus.CHANGES_REQUESTED) {
                    verificationMetrics.recordCaseResubmitted();
                } else {
                    verificationMetrics.recordCaseSubmitted();
                }
            }
            verificationMetrics.recordSyncEvent("SUCCESS", false);
        } catch (Exception ex) {
            log.debug("Metric recording failed during synchronizeStatus: {}", ex.getMessage());
        }

        return savedCase;
    }

    /**
     * Inspects the current sync status and drift between CompanyVerificationCase and Company.
     */
    @Transactional(readOnly = true)
    public VerificationSyncStatusResponse getSyncStatus(Long caseId) {
        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));

        Company company = vCase.getCompany();
        if (company != null) {
            company = companyRepository.findById(company.getId()).orElse(company);
        }

        String authStatus = vCase.getStatus().name();
        String companyVerStatus = company != null ? company.getVerificationStatus() : "NONE";
        String companyVer = company != null ? company.getVerification() : "NONE";
        String operationalStatus = company != null ? company.getStatus() : "NONE";

        boolean onboardingCompleted = false;
        if (company != null) {
            Optional<CompanyOnboarding> onboarding = onboardingRepository.findByCompanyId(company.getId());
            if (onboarding.isPresent()) {
                onboardingCompleted = onboarding.get().isVerificationCompleted();
            }
        }

        boolean statusMatch = authStatus.equalsIgnoreCase(companyVerStatus);
        boolean verMatch = (vCase.getStatus() == VerificationCaseStatus.APPROVED && "VERIFIED".equalsIgnoreCase(companyVer))
                || (vCase.getStatus() != VerificationCaseStatus.APPROVED && !"VERIFIED".equalsIgnoreCase(companyVer));
        boolean onboardingMatch = (vCase.getStatus() == VerificationCaseStatus.APPROVED && onboardingCompleted)
                || (vCase.getStatus() != VerificationCaseStatus.APPROVED && !onboardingCompleted);

        boolean inSync = statusMatch && verMatch && onboardingMatch;
        boolean recruitmentEligible = vCase.getStatus() == VerificationCaseStatus.APPROVED
                && company != null && !Boolean.TRUE.equals(company.getDeleted())
                && !"SUSPENDED".equalsIgnoreCase(company.getStatus());

        String message = inSync
                ? "Authoritative verification status is synchronized across all dependent systems."
                : "Drift detected between authoritative case (" + authStatus + ") and company record (" + companyVerStatus + "). Reconciliation recommended.";

        return VerificationSyncStatusResponse.builder()
                .caseId(vCase.getId())
                .caseNumber(vCase.getCaseNumber())
                .companyId(company != null ? company.getId() : null)
                .companyName(company != null ? company.getName() : null)
                .authoritativeStatus(authStatus)
                .companyVerificationStatus(companyVerStatus)
                .companyVerification(companyVer)
                .companyOperationalStatus(operationalStatus)
                .onboardingCompleted(onboardingCompleted)
                .syncStatus(vCase.getSyncStatus())
                .lastSyncedAt(vCase.getLastSyncedAt() != null ? vCase.getLastSyncedAt() : vCase.getUpdatedAt())
                .inSync(inSync)
                .aggregateVersion(vCase.getVersion())
                .recruitmentEligible(recruitmentEligible)
                .syncMessage(message)
                .build();
    }

    /**
     * Reconciles any drift between the authoritative verification case and dependent company records.
     */
    @Transactional
    public ReconciliationReportResponse reconcileCompany(Long companyId, String actorEmail) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        Optional<CompanyVerificationCase> vCaseOpt = caseRepository.findByCompanyId(companyId);
        if (vCaseOpt.isEmpty()) {
            return ReconciliationReportResponse.builder()
                    .totalEvaluated(1)
                    .driftDetectedCount(0)
                    .repairedCount(0)
                    .failedCount(0)
                    .details(List.of("No verification case exists for company ID " + companyId + "; nothing to reconcile."))
                    .completedAt(LocalDateTime.now())
                    .triggeredBy(actorEmail)
                    .build();
        }

        CompanyVerificationCase vCase = vCaseOpt.get();
        VerificationCaseStatus authoritative = vCase.getStatus();

        boolean statusDrift = !authoritative.name().equalsIgnoreCase(company.getVerificationStatus());
        boolean verDrift = (authoritative == VerificationCaseStatus.APPROVED && !"VERIFIED".equalsIgnoreCase(company.getVerification()))
                || (authoritative != VerificationCaseStatus.APPROVED && "VERIFIED".equalsIgnoreCase(company.getVerification()));

        boolean onboardingDrift = false;
        Optional<CompanyOnboarding> onboardingOpt = onboardingRepository.findByCompanyId(companyId);
        if (onboardingOpt.isPresent()) {
            boolean isCompleted = onboardingOpt.get().isVerificationCompleted();
            onboardingDrift = (authoritative == VerificationCaseStatus.APPROVED && !isCompleted)
                    || (authoritative != VerificationCaseStatus.APPROVED && isCompleted);
        }

        boolean drift = statusDrift || verDrift || onboardingDrift;
        List<String> details = new ArrayList<>();

        if (drift) {
            log.warn("Reconciling status drift for company {}: case={}, companyStatus={}, verification={}",
                    companyId, authoritative, company.getVerificationStatus(), company.getVerification());

            company.setVerificationStatus(authoritative.name());
            company.setVerification(authoritative == VerificationCaseStatus.APPROVED ? "VERIFIED" : "UNVERIFIED");

            if (authoritative == VerificationCaseStatus.APPROVED) {
                company.setStatus("ACTIVE");
            } else if (authoritative == VerificationCaseStatus.REJECTED) {
                company.setStatus("REJECTED");
            } else if (authoritative == VerificationCaseStatus.SUSPENDED) {
                company.setStatus("SUSPENDED");
            }
            companyRepository.saveAndFlush(company);

            if (authoritative == VerificationCaseStatus.REJECTED || authoritative == VerificationCaseStatus.SUSPENDED) {
                deactivateActiveJobPostings(companyId);
            }

            if (onboardingOpt.isPresent()) {
                CompanyOnboarding ob = onboardingOpt.get();
                ob.setVerificationCompleted(authoritative == VerificationCaseStatus.APPROVED);
                onboardingRepository.saveAndFlush(ob);
            }

            vCase.setLastSyncedAt(LocalDateTime.now());
            vCase.setSyncStatus("SYNCED");
            caseRepository.saveAndFlush(vCase);

            cacheInvalidationService.invalidateCompanyVerification(companyId);
            cacheInvalidationService.invalidateCompanyDashboard(companyId);

            String eventId = UUID.randomUUID().toString();
            CompanyVerificationSyncEvent syncEvent = CompanyVerificationSyncEvent.builder()
                    .eventId(eventId)
                    .caseId(vCase.getId())
                    .companyId(companyId)
                    .fromStatus(null)
                    .toStatus(authoritative)
                    .aggregateVersion(vCase.getVersion())
                    .actorEmail(actorEmail)
                    .syncStatus("DRIFT_REPAIRED")
                    .details("Reconciliation successfully repaired drift to authoritative status: " + authoritative)
                    .idempotencyKey("RECONCILE-" + companyId + "-" + vCase.getVersion() + "-" + System.currentTimeMillis())
                    .createdAt(LocalDateTime.now())
                    .build();
            syncEventRepository.save(syncEvent);

            details.add("Repaired drift: authoritative status " + authoritative + " synchronized to company " + company.getName());
        } else {
            vCase.setLastSyncedAt(LocalDateTime.now());
            vCase.setSyncStatus("SYNCED");
            caseRepository.saveAndFlush(vCase);
            details.add("Company " + company.getName() + " is already in complete synchronization (Status: " + authoritative + ").");
        }

        try {
            verificationMetrics.recordSyncEvent("SUCCESS", drift);
        } catch (Exception ex) {
            log.debug("Metric recording failed for reconciliation: {}", ex.getMessage());
        }

        return ReconciliationReportResponse.builder()
                .totalEvaluated(1)
                .driftDetectedCount(drift ? 1 : 0)
                .repairedCount(drift ? 1 : 0)
                .failedCount(0)
                .details(details)
                .completedAt(LocalDateTime.now())
                .triggeredBy(actorEmail)
                .build();
    }

    /**
     * Reconciles all active verification cases and repairs any detected state drift.
     */
    @Transactional
    public ReconciliationReportResponse reconcileAll(String actorEmail) {
        List<CompanyVerificationCase> allCases = caseRepository.findAll();
        int total = allCases.size();
        int driftCount = 0;
        int repairedCount = 0;
        int failedCount = 0;
        List<String> details = new ArrayList<>();

        for (CompanyVerificationCase vCase : allCases) {
            try {
                if (vCase.getCompany() == null) continue;
                Long compId = vCase.getCompany().getId();
                ReconciliationReportResponse report = reconcileCompany(compId, actorEmail);
                if (report.getDriftDetectedCount() > 0) {
                    driftCount += report.getDriftDetectedCount();
                    repairedCount += report.getRepairedCount();
                    details.addAll(report.getDetails());
                }
            } catch (Exception ex) {
                failedCount++;
                log.error("Failed to reconcile case {}: {}", vCase.getId(), ex.getMessage(), ex);
                details.add("Failed reconciliation for case " + vCase.getId() + ": " + ex.getMessage());
            }
        }

        log.info("Batch reconciliation completed: {} evaluated, {} drifts repaired, {} failures",
                total, repairedCount, failedCount);

        return ReconciliationReportResponse.builder()
                .totalEvaluated(total)
                .driftDetectedCount(driftCount)
                .repairedCount(repairedCount)
                .failedCount(failedCount)
                .details(details)
                .completedAt(LocalDateTime.now())
                .triggeredBy(actorEmail)
                .build();
    }

    /**
     * Applies an incoming synchronization event safely with stale and duplicate checking.
     */
    @Transactional
    public boolean applyIncomingEvent(String eventId,
                                      Long caseId,
                                      VerificationCaseStatus toStatus,
                                      Long eventVersion,
                                      String actorEmail,
                                      String reason) {
        CompanyVerificationCase vCase = caseRepository.findById(caseId).orElse(null);
        if (vCase == null) {
            log.warn("Cannot apply incoming sync event {}: case {} not found", eventId, caseId);
            return false;
        }

        // 1. Stale event check: if current version is greater than event version, drop stale event
        if (eventVersion != null && vCase.getVersion() != null && eventVersion < vCase.getVersion()) {
            log.warn("Dropping stale verification sync event {}: eventVersion {} < caseVersion {} on case {}",
                    eventId, eventVersion, vCase.getVersion(), caseId);
            return false;
        }

        // 1b. Duplicate check by event ID
        if (eventId != null && syncEventRepository.existsByEventId(eventId)) {
            log.info("Skipping duplicate sync event {}: already recorded in sync event ledger", eventId);
            return false;
        }

        // 2. Duplicate check: if case already matches toStatus
        if (vCase.getStatus() == toStatus) {
            log.info("Skipping duplicate sync event {}: case {} already in status {}", eventId, caseId, toStatus);
            return true;
        }

        // 3. Apply synchronization
        synchronizeStatus(vCase, toStatus, actorEmail, reason, Map.of("replayedEventId", eventId));
        return true;
    }

    /**
     * Applies an incoming domain event.
     */
    @Transactional
    public boolean applyIncomingEvent(CompanyVerificationStatusChangedEvent event) {
        if (event == null) return false;
        return applyIncomingEvent(
                event.getEventId(),
                event.getCaseId(),
                event.getToStatus(),
                event.getAggregateVersion(),
                event.getActorEmail(),
                event.getReason()
        );
    }

    private void deactivateActiveJobPostings(Long companyId) {
        if (companyId == null || jobPostingRepositoryProvider == null) return;
        try {
            com.hyrrapp.modules.superadmin.repository.JobPostingRepository repo = jobPostingRepositoryProvider.getIfAvailable();
            if (repo == null) return;
            List<com.hyrrapp.modules.superadmin.entity.JobPosting> activeJobs = repo.findByCompanyId(companyId).stream()
                    .filter(j -> "ACTIVE".equalsIgnoreCase(j.getStatus()))
                    .toList();
            if (!activeJobs.isEmpty()) {
                for (com.hyrrapp.modules.superadmin.entity.JobPosting job : activeJobs) {
                    job.setStatus("SUSPENDED");
                }
                repo.saveAllAndFlush(activeJobs);
                log.info("Suspended {} active job postings for non-compliant company {}", activeJobs.size(), companyId);
            }
        } catch (Exception ex) {
            log.warn("Failed to suspend active job postings for company {}: {}", companyId, ex.getMessage());
        }
    }
}
