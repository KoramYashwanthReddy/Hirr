package com.hyrrapp.modules.recruitment.consistency.service.impl;

import com.hyrrapp.common.saga.SagaCoordinator;
import com.hyrrapp.common.saga.SagaInstanceRepository;
import com.hyrrapp.common.saga.SagaStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import com.hyrrapp.modules.calendar.entity.CalendarSyncStatus;
import com.hyrrapp.modules.calendar.entity.ExternalCalendarEvent;
import com.hyrrapp.modules.calendar.repository.ExternalCalendarEventRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.consistency.dto.*;
import com.hyrrapp.modules.recruitment.consistency.entity.RecruitmentReconciliationLog;
import com.hyrrapp.modules.recruitment.consistency.enums.CompensationEligibility;
import com.hyrrapp.modules.recruitment.consistency.enums.ReconciliationStatus;
import com.hyrrapp.modules.recruitment.consistency.enums.ReconciliationType;
import com.hyrrapp.modules.recruitment.consistency.repository.RecruitmentReconciliationLogRepository;
import com.hyrrapp.modules.recruitment.consistency.service.RecruitmentCompensationGuard;
import com.hyrrapp.modules.recruitment.consistency.service.RecruitmentDistributedConsistencyService;
import com.hyrrapp.modules.recruitment.entity.FinalHiringConfirmation;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.entity.PreHireWorkflow;
import com.hyrrapp.modules.recruitment.enums.FinalHiringReadinessStatus;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.enums.PreHireWorkflowStatus;
import com.hyrrapp.modules.recruitment.repository.FinalHiringConfirmationRepository;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.recruitment.repository.PreHireWorkflowRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Enterprise Implementation of Distributed Consistency, Reconciliation & Compensation (Module 31).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RecruitmentDistributedConsistencyServiceImpl implements RecruitmentDistributedConsistencyService {

    private final JobOfferRepository jobOfferRepository;
    private final PreHireWorkflowRepository preHireWorkflowRepository;
    private final FinalHiringConfirmationRepository finalHiringConfirmationRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final ExternalCalendarEventRepository externalCalendarEventRepository;
    private final RecruitmentReconciliationLogRepository reconciliationLogRepository;
    private final RecruitmentCompensationGuard compensationGuard;

    @Autowired(required = false)
    private SagaCoordinator sagaCoordinator;

    @Autowired(required = false)
    private SagaInstanceRepository sagaInstanceRepository;

    @Autowired(required = false)
    private ConsumerInboxRepository consumerInboxRepository;

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public ReconciliationDiscrepancyDto reconcileOfferAcceptance(Long companyId, Long offerId, String operator) {
        log.info("Reconciling offer acceptance: companyId={}, offerId={}, operator={}", companyId, offerId, operator);

        Optional<JobOffer> offerOpt = (companyId != null)
                ? jobOfferRepository.findByIdAndCompanyId(offerId, companyId)
                : jobOfferRepository.findById(offerId);

        if (offerOpt.isEmpty()) {
            return recordLog(ReconciliationType.OFFER_ACCEPTANCE_ONBOARDING, "JobOffer", offerId, companyId,
                    ReconciliationStatus.FAILED, "JobOffer not found with ID: " + offerId, "NONE", operator);
        }

        JobOffer offer = offerOpt.get();
        if (offer.getStatus() != OfferStatus.ACCEPTED) {
            return recordLog(ReconciliationType.OFFER_ACCEPTANCE_ONBOARDING, "JobOffer", offerId, offer.getCompanyId(),
                    ReconciliationStatus.CONSISTENT, "Offer is in status " + offer.getStatus() + "; no onboarding staging required", "NONE", operator);
        }

        boolean workflowExists = preHireWorkflowRepository.existsByApplicationId(offer.getApplicationId());
        if (workflowExists) {
            return recordLog(ReconciliationType.OFFER_ACCEPTANCE_ONBOARDING, "JobOffer", offerId, offer.getCompanyId(),
                    ReconciliationStatus.CONSISTENT, "PreHireWorkflow exists and matches accepted offer", "NONE", operator);
        }

        // Discrepancy detected: Accepted offer lacks active PreHireWorkflow
        log.warn("Discrepancy detected: JobOffer [{}] accepted but PreHireWorkflow is missing for application [{}]",
                offerId, offer.getApplicationId());

        PreHireWorkflow newWorkflow = PreHireWorkflow.builder()
                .companyId(offer.getCompanyId())
                .applicationId(offer.getApplicationId())
                .candidateId(offer.getCandidateId())
                .offerId(offer.getId())
                .offerVersion(offer.getVersion() != null ? offer.getVersion().intValue() : 1)
                .status(PreHireWorkflowStatus.INITIATED)
                .readinessStatus(FinalHiringReadinessStatus.AWAITING_CANDIDATE_SUBMISSION)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        preHireWorkflowRepository.save(newWorkflow);

        return recordLog(ReconciliationType.OFFER_ACCEPTANCE_ONBOARDING, "JobOffer", offerId, offer.getCompanyId(),
                ReconciliationStatus.RECONCILED,
                "Discrepancy resolved: Created missing PreHireWorkflow ID " + newWorkflow.getId(),
                "FORWARD_RECOVERY_PREHIRE_STAGED", operator);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public ReconciliationDiscrepancyDto reconcileFinalHiring(Long companyId, Long confirmationId, String operator) {
        log.info("Reconciling final hiring confirmation: companyId={}, confirmationId={}, operator={}", companyId, confirmationId, operator);

        Optional<FinalHiringConfirmation> confirmationOpt = finalHiringConfirmationRepository.findById(confirmationId);
        if (confirmationOpt.isEmpty()) {
            return recordLog(ReconciliationType.FINAL_HIRING_APPLICATION_SYNC, "FinalHiringConfirmation", confirmationId,
                    companyId, ReconciliationStatus.FAILED, "Confirmation not found with ID: " + confirmationId, "NONE", operator);
        }

        FinalHiringConfirmation confirmation = confirmationOpt.get();
        Optional<JobApplication> appOpt = jobApplicationRepository.findById(confirmation.getApplicationId());
        if (appOpt.isEmpty()) {
            return recordLog(ReconciliationType.FINAL_HIRING_APPLICATION_SYNC, "FinalHiringConfirmation", confirmationId,
                    companyId, ReconciliationStatus.FAILED, "JobApplication not found with ID: " + confirmation.getApplicationId(), "NONE", operator);
        }

        JobApplication application = appOpt.get();
        if (application.getStatus() == ApplicationStatus.HIRED) {
            return recordLog(ReconciliationType.FINAL_HIRING_APPLICATION_SYNC, "FinalHiringConfirmation", confirmationId,
                    companyId, ReconciliationStatus.CONSISTENT, "JobApplication status already HIRED", "NONE", operator);
        }

        // Discrepancy detected: Final hiring confirmed but JobApplication status was not synchronized
        log.warn("Discrepancy detected: FinalHiringConfirmation [{}] exists, but JobApplication [{}] is in status [{}]",
                confirmationId, application.getId(), application.getStatus());

        application.setStatus(ApplicationStatus.HIRED);
        application.setUpdatedAt(LocalDateTime.now());
        jobApplicationRepository.save(application);

        return recordLog(ReconciliationType.FINAL_HIRING_APPLICATION_SYNC, "FinalHiringConfirmation", confirmationId,
                companyId, ReconciliationStatus.RECONCILED,
                "Discrepancy resolved: JobApplication status forward-recovered to HIRED",
                "FORWARD_RECOVERY_APPLICATION_HIRED_SET", operator);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public ReconciliationDiscrepancyDto reconcileInterviewCalendarSync(Long companyId, Long interviewId, String operator) {
        log.info("Reconciling interview calendar sync: companyId={}, interviewId={}, operator={}", companyId, interviewId, operator);

        Optional<Interview> interviewOpt = (companyId != null)
                ? interviewRepository.findByIdAndCompanyId(interviewId, companyId)
                : interviewRepository.findById(interviewId);

        if (interviewOpt.isEmpty()) {
            return recordLog(ReconciliationType.INTERVIEW_CALENDAR_SYNC, "Interview", interviewId,
                    companyId, ReconciliationStatus.FAILED, "Interview not found with ID: " + interviewId, "NONE", operator);
        }

        Interview interview = interviewOpt.get();
        if (interview.getStatus() != InterviewStatus.SCHEDULED) {
            return recordLog(ReconciliationType.INTERVIEW_CALENDAR_SYNC, "Interview", interviewId,
                    companyId, ReconciliationStatus.CONSISTENT, "Interview is in status " + interview.getStatus() + "; active sync not required", "NONE", operator);
        }

        List<ExternalCalendarEvent> mappings = externalCalendarEventRepository.findByInterviewId(interviewId);
        if (mappings.isEmpty()) {
            // Discrepancy: Interview is SCHEDULED but external calendar mapping is absent
            return recordLog(ReconciliationType.INTERVIEW_CALENDAR_SYNC, "Interview", interviewId,
                    companyId, ReconciliationStatus.DISCREPANCY_DETECTED,
                    "Interview is SCHEDULED but external calendar mapping is missing",
                    "CALENDAR_SYNC_MAPPING_FLAGGED", operator);
        }

        boolean allSynced = mappings.stream().allMatch(m -> m.getSyncStatus() == CalendarSyncStatus.SYNCED);
        if (allSynced) {
            return recordLog(ReconciliationType.INTERVIEW_CALENDAR_SYNC, "Interview", interviewId,
                    companyId, ReconciliationStatus.CONSISTENT, "All external calendar mappings are in SYNCED status", "NONE", operator);
        }

        // Discrepancy: some mappings are in PENDING or FAILED status
        for (ExternalCalendarEvent mapping : mappings) {
            if (mapping.getSyncStatus() != CalendarSyncStatus.SYNCED) {
                mapping.setSyncStatus(CalendarSyncStatus.PENDING);
                mapping.setLastSyncAttemptAt(LocalDateTime.now());
                externalCalendarEventRepository.save(mapping);
            }
        }

        return recordLog(ReconciliationType.INTERVIEW_CALENDAR_SYNC, "Interview", interviewId,
                companyId, ReconciliationStatus.RECONCILED,
                "Discrepancy resolved: External calendar sync status reset to PENDING for retry",
                "CALENDAR_SYNC_RETRY_SCHEDULED", operator);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public ReconciliationSummaryDto executeReconciliationSweep(Long companyId, String operator) {
        log.info("Executing comprehensive reconciliation sweep: companyId={}, operator={}", companyId, operator);

        List<ReconciliationDiscrepancyDto> results = new ArrayList<>();
        long totalChecked = 0;
        long consistentCount = 0;
        long discrepanciesDetected = 0;
        long reconciledCount = 0;
        long failedCount = 0;
        long manualCount = 0;

        // 1. Reconcile all ACCEPTED job offers
        List<JobOffer> offers = (companyId != null)
                ? jobOfferRepository.findByCompanyId(companyId)
                : jobOfferRepository.findAll();

        for (JobOffer offer : offers) {
            if (offer.getStatus() == OfferStatus.ACCEPTED) {
                totalChecked++;
                ReconciliationDiscrepancyDto res = reconcileOfferAcceptance(companyId, offer.getId(), operator);
                results.add(res);
                if (res.getStatus() == ReconciliationStatus.CONSISTENT) consistentCount++;
                else if (res.getStatus() == ReconciliationStatus.RECONCILED) { discrepanciesDetected++; reconciledCount++; }
                else if (res.getStatus() == ReconciliationStatus.MANUAL_INTERVENTION_REQUIRED) { discrepanciesDetected++; manualCount++; }
                else if (res.getStatus() == ReconciliationStatus.FAILED) { failedCount++; }
            }
        }

        // 2. Reconcile Final Hiring Confirmations
        List<FinalHiringConfirmation> confirmations = finalHiringConfirmationRepository.findAll();
        for (FinalHiringConfirmation conf : confirmations) {
            totalChecked++;
            ReconciliationDiscrepancyDto res = reconcileFinalHiring(companyId, conf.getId(), operator);
            results.add(res);
            if (res.getStatus() == ReconciliationStatus.CONSISTENT) consistentCount++;
            else if (res.getStatus() == ReconciliationStatus.RECONCILED) { discrepanciesDetected++; reconciledCount++; }
            else if (res.getStatus() == ReconciliationStatus.MANUAL_INTERVENTION_REQUIRED) { discrepanciesDetected++; manualCount++; }
            else if (res.getStatus() == ReconciliationStatus.FAILED) { failedCount++; }
        }

        // 3. Reconcile SCHEDULED interviews
        List<Interview> interviews = (companyId != null)
                ? interviewRepository.findAll() // Specification or filter by company if available
                : interviewRepository.findAll();

        for (Interview interview : interviews) {
            if (interview.getStatus() == InterviewStatus.SCHEDULED) {
                totalChecked++;
                ReconciliationDiscrepancyDto res = reconcileInterviewCalendarSync(companyId, interview.getId(), operator);
                results.add(res);
                if (res.getStatus() == ReconciliationStatus.CONSISTENT) consistentCount++;
                else if (res.getStatus() == ReconciliationStatus.RECONCILED) { discrepanciesDetected++; reconciledCount++; }
                else if (res.getStatus() == ReconciliationStatus.DISCREPANCY_DETECTED) { discrepanciesDetected++; }
                else if (res.getStatus() == ReconciliationStatus.FAILED) { failedCount++; }
            }
        }

        return ReconciliationSummaryDto.builder()
                .companyId(companyId)
                .totalChecked(totalChecked)
                .consistentCount(consistentCount)
                .discrepanciesDetected(discrepanciesDetected)
                .reconciledCount(reconciledCount)
                .failedCount(failedCount)
                .manualInterventionCount(manualCount)
                .discrepancies(results)
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public CompensationResultDto compensateInterviewCancellation(Long companyId, Long interviewId, String reason, String operator) {
        log.info("Compensating interview cancellation: companyId={}, interviewId={}, operator={}, reason={}",
                companyId, interviewId, operator, reason);

        Optional<Interview> interviewOpt = (companyId != null)
                ? interviewRepository.findByIdAndCompanyId(interviewId, companyId)
                : interviewRepository.findById(interviewId);

        if (interviewOpt.isEmpty()) {
            return CompensationResultDto.builder()
                    .eligible(false)
                    .eligibilityStatus(CompensationEligibility.FORBIDDEN_POLICY)
                    .entityType("Interview")
                    .entityId(interviewId)
                    .message("Interview not found with id: " + interviewId)
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        Interview interview = interviewOpt.get();
        CompensationEligibility eligibility = compensationGuard.evaluateInterviewCompensation(interview);

        if (eligibility != CompensationEligibility.PERMITTED) {
            return CompensationResultDto.builder()
                    .eligible(false)
                    .eligibilityStatus(eligibility)
                    .entityType("Interview")
                    .entityId(interviewId)
                    .previousStatus(interview.getStatus().name())
                    .message("Interview compensation not permitted for status: " + interview.getStatus())
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        String previousStatus = interview.getStatus().name();
        interview.setStatus(InterviewStatus.CANCELLED);
        interviewRepository.save(interview);

        // Cancel all external calendar mappings
        List<ExternalCalendarEvent> mappings = externalCalendarEventRepository.findByInterviewId(interviewId);
        for (ExternalCalendarEvent mapping : mappings) {
            mapping.setSyncStatus(CalendarSyncStatus.CANCELLED);
            mapping.setLastSyncAttemptAt(LocalDateTime.now());
            externalCalendarEventRepository.save(mapping);
        }

        recordLog(ReconciliationType.INTERVIEW_CALENDAR_SYNC, "Interview", interviewId, companyId,
                ReconciliationStatus.RECONCILED,
                "Authorized compensation executed: Interview CANCELLED, calendar sync marked CANCELLED. Reason: " + reason,
                "COMPENSATION_INTERVIEW_CANCELLED", operator);

        return CompensationResultDto.builder()
                .eligible(true)
                .eligibilityStatus(CompensationEligibility.PERMITTED)
                .entityType("Interview")
                .entityId(interviewId)
                .actionTaken("INTERVIEW_CANCELLED_CALENDAR_INVITES_REVOKED")
                .previousStatus(previousStatus)
                .newStatus(InterviewStatus.CANCELLED.name())
                .reason(reason)
                .operator(operator)
                .message("Interview cancelled and external calendar reservations revoked successfully")
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public CompensationResultDto compensateOfferRetraction(Long companyId, Long offerId, String reason, String operator) {
        log.info("Compensating offer retraction: companyId={}, offerId={}, operator={}, reason={}",
                companyId, offerId, operator, reason);

        Optional<JobOffer> offerOpt = (companyId != null)
                ? jobOfferRepository.findByIdAndCompanyId(offerId, companyId)
                : jobOfferRepository.findById(offerId);

        if (offerOpt.isEmpty()) {
            return CompensationResultDto.builder()
                    .eligible(false)
                    .eligibilityStatus(CompensationEligibility.FORBIDDEN_POLICY)
                    .entityType("JobOffer")
                    .entityId(offerId)
                    .message("JobOffer not found with id: " + offerId)
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        JobOffer offer = offerOpt.get();
        CompensationEligibility eligibility = compensationGuard.evaluateOfferCompensation(offer);

        if (eligibility == CompensationEligibility.REQUIRES_MANUAL_INTERVENTION) {
            recordLog(ReconciliationType.OFFER_ACCEPTANCE_ONBOARDING, "JobOffer", offerId, companyId,
                    ReconciliationStatus.MANUAL_INTERVENTION_REQUIRED,
                    "Automated offer retraction rejected by policy: Candidate has already ACCEPTED offer. Reason: " + reason,
                    "COMPENSATION_BLOCKED_POLICY", operator);

            return CompensationResultDto.builder()
                    .eligible(false)
                    .eligibilityStatus(CompensationEligibility.REQUIRES_MANUAL_INTERVENTION)
                    .entityType("JobOffer")
                    .entityId(offerId)
                    .previousStatus(offer.getStatus().name())
                    .message("Candidate-accepted offer cannot be automatically reversed. Requires formal HR and legal manual intervention.")
                    .reason(reason)
                    .operator(operator)
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        if (eligibility == CompensationEligibility.FORBIDDEN_POLICY) {
            return CompensationResultDto.builder()
                    .eligible(false)
                    .eligibilityStatus(CompensationEligibility.FORBIDDEN_POLICY)
                    .entityType("JobOffer")
                    .entityId(offerId)
                    .previousStatus(offer.getStatus().name())
                    .message("Offer cannot be retracted in terminal status: " + offer.getStatus())
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        String previousStatus = offer.getStatus().name();
        offer.setStatus(OfferStatus.WITHDRAWN);
        jobOfferRepository.save(offer);

        recordLog(ReconciliationType.OFFER_ACCEPTANCE_ONBOARDING, "JobOffer", offerId, companyId,
                ReconciliationStatus.RECONCILED,
                "Authorized compensation executed: Offer retracted to WITHDRAWN status before candidate acceptance. Reason: " + reason,
                "COMPENSATION_OFFER_WITHDRAWN", operator);

        return CompensationResultDto.builder()
                .eligible(true)
                .eligibilityStatus(CompensationEligibility.PERMITTED)
                .entityType("JobOffer")
                .entityId(offerId)
                .actionTaken("OFFER_WITHDRAWN")
                .previousStatus(previousStatus)
                .newStatus(OfferStatus.WITHDRAWN.name())
                .reason(reason)
                .operator(operator)
                .message("Offer retracted successfully prior to candidate acceptance")
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public DistributedWorkflowHealthDto getWorkflowHealth(Long companyId) {
        long activeSagas = (sagaInstanceRepository != null)
                ? sagaInstanceRepository.countByStatus(SagaStatus.RUNNING) : 0;
        long stalledSagas = (sagaInstanceRepository != null)
                ? sagaInstanceRepository.countByStatus(SagaStatus.MANUAL_INTERVENTION_REQUIRED) : 0;
        long manualIntervention = (companyId != null)
                ? reconciliationLogRepository.countByCompanyIdAndStatus(companyId, ReconciliationStatus.MANUAL_INTERVENTION_REQUIRED)
                : reconciliationLogRepository.countByStatus(ReconciliationStatus.MANUAL_INTERVENTION_REQUIRED);
        long discrepancies = (companyId != null)
                ? reconciliationLogRepository.countByCompanyIdAndStatus(companyId, ReconciliationStatus.DISCREPANCY_DETECTED)
                : reconciliationLogRepository.countByStatus(ReconciliationStatus.DISCREPANCY_DETECTED);
        long quarantined = (consumerInboxRepository != null)
                ? consumerInboxRepository.countByStatus("QUARANTINED") : 0;

        String healthStatus = (manualIntervention > 0 || quarantined > 0) ? "DEGRADED" : "HEALTHY";

        Map<String, Long> breakdown = new HashMap<>();
        breakdown.put("activeSagas", activeSagas);
        breakdown.put("stalledSagas", stalledSagas);
        breakdown.put("manualInterventionRequired", manualIntervention);
        breakdown.put("discrepanciesDetected", discrepancies);
        breakdown.put("quarantinedEvents", quarantined);

        return DistributedWorkflowHealthDto.builder()
                .status(healthStatus)
                .activeSagasCount(activeSagas)
                .stalledSagasCount(stalledSagas)
                .reconciliationRequiredCount(discrepancies)
                .quarantinedInboxCount(quarantined)
                .manualInterventionCount(manualIntervention)
                .lastReconciliationSweep(LocalDateTime.now())
                .metricsBreakdown(breakdown)
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReconciliationDiscrepancyDto> getRecentDiscrepancies(Long companyId) {
        List<RecruitmentReconciliationLog> logs = (companyId != null)
                ? reconciliationLogRepository.findByCompanyId(companyId)
                : reconciliationLogRepository.findAll();

        return logs.stream().map(this::toDto).toList();
    }

    private ReconciliationDiscrepancyDto recordLog(ReconciliationType type, String entityType, Long entityId,
                                                  Long companyId, ReconciliationStatus status, String details,
                                                  String actionTaken, String operator) {
        RecruitmentReconciliationLog logEntity = RecruitmentReconciliationLog.builder()
                .reconciliationType(type)
                .entityType(entityType)
                .entityId(entityId != null ? entityId : 0L)
                .companyId(companyId != null ? companyId : 1L)
                .status(status)
                .discrepancyDetails(details)
                .actionTaken(actionTaken)
                .operator(operator != null ? operator : "SYSTEM")
                .reconciledAt(LocalDateTime.now())
                .build();

        RecruitmentReconciliationLog saved = reconciliationLogRepository.save(logEntity);
        return toDto(saved);
    }

    private ReconciliationDiscrepancyDto toDto(RecruitmentReconciliationLog log) {
        return ReconciliationDiscrepancyDto.builder()
                .id(log.getId())
                .reconciliationType(log.getReconciliationType())
                .entityType(log.getEntityType())
                .entityId(log.getEntityId())
                .companyId(log.getCompanyId())
                .status(log.getStatus())
                .discrepancyDetails(log.getDiscrepancyDetails())
                .actionTaken(log.getActionTaken())
                .operator(log.getOperator())
                .reconciledAt(log.getReconciledAt())
                .build();
    }
}

