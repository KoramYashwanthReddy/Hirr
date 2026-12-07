package com.hyrrapp.common.policy.enforcement.parity;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.policy.enforcement.PolicyEnforcementException;
import com.hyrrapp.common.policy.enforcement.entity.DiscrepancyAuditEntity;
import com.hyrrapp.common.policy.enforcement.entity.EnforcementDiscrepancyEntity;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.DiscrepancyLifecycleState;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.DiscrepancySeverity;
import com.hyrrapp.common.policy.enforcement.repository.DiscrepancyAuditRepository;
import com.hyrrapp.common.policy.enforcement.repository.EnforcementDiscrepancyRepository;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Discrepancy Management & Remediation Registry (Part N).
 * Handles deduplication, severity assignment, lifecycle governance,
 * intentional-difference restriction (never allowing mandatory security violations),
 * reopening on recurrence, and immutable audit history.
 */
@Service
@RequiredArgsConstructor
public class EnforcementDiscrepancyService {

    public static final Set<String> MANDATORY_SECURITY_CLASSIFICATIONS = Set.of(
            "UNAUTHORIZED_ACCESS_EXPANSION",
            "UNAUTHORIZED_CROSS_TENANT_ACCESS",
            "PROTECTED_PERMISSION_BYPASS",
            "MISSING_EXPLICIT_DENY",
            "MISSING_MANDATORY_OBLIGATION",
            "FIELD_DISCLOSURE_REGRESSION",
            "AUTHENTICATION_REQUIREMENT_REGRESSION",
            "LEGACY_SECURITY_DEFECT"
    );

    private static final List<String> CLOSED_STATES = List.of(
            DiscrepancyLifecycleState.VERIFIED.name(),
            DiscrepancyLifecycleState.APPROVED_INTENTIONAL_DIFFERENCE.name()
    );

    private final EnforcementDiscrepancyRepository discrepancyRepository;
    private final DiscrepancyAuditRepository auditRepository;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final ObjectMapper objectMapper;

    @Transactional
    public EnforcementDiscrepancyEntity recordOrDeduplicate(
            Long companyId,
            String domainId,
            String adapterId,
            String enforcementPointId,
            String classification,
            DiscrepancySeverity severity,
            String baselineOutcome,
            String canonicalOutcome,
            List<String> changedRestrictions,
            String policyReleaseId,
            long securityRevision,
            String actor) {
        String dedupKey = domainId + "|" + adapterId + "|" + enforcementPointId + "|" + classification + "|" + (companyId == null ? "PLATFORM" : companyId);
        Instant now = Instant.now();
        EnforcementDiscrepancyEntity existing = discrepancyRepository.findByDedupKey(dedupKey).orElse(null);

        if (existing != null) {
            String prevState = existing.getLifecycleState();
            existing.setOccurrenceCount(existing.getOccurrenceCount() + 1);
            existing.setPolicyReleaseId(policyReleaseId);
            existing.setSecurityRevision(securityRevision);
            existing.setChangedRestrictionsJson(toJson(changedRestrictions == null ? List.of() : changedRestrictions));
            existing.setUpdatedAt(now);

            if (CLOSED_STATES.contains(prevState)
                    && !DiscrepancyLifecycleState.APPROVED_INTENTIONAL_DIFFERENCE.name().equals(prevState)) {
                existing.setLifecycleState(DiscrepancyLifecycleState.REOPENED.name());
                recordAudit(existing.getId(), "REOPEN_ON_RECURRENCE", prevState,
                        DiscrepancyLifecycleState.REOPENED.name(), actor, "Discrepancy recurred after verification");
            }
            return discrepancyRepository.save(existing);
        }

        String id = UUID.randomUUID().toString();
        EnforcementDiscrepancyEntity created = EnforcementDiscrepancyEntity.builder()
                .id(id)
                .dedupKey(dedupKey)
                .companyId(companyId)
                .domainId(domainId)
                .adapterId(adapterId)
                .enforcementPointId(enforcementPointId)
                .classification(classification)
                .severity(severity.name())
                .lifecycleState(DiscrepancyLifecycleState.DETECTED.name())
                .baselineOutcome(baselineOutcome)
                .canonicalOutcome(canonicalOutcome)
                .changedRestrictionsJson(toJson(changedRestrictions == null ? List.of() : changedRestrictions))
                .policyReleaseId(policyReleaseId)
                .securityRevision(securityRevision)
                .occurrenceCount(1L)
                .detectedAt(now)
                .updatedAt(now)
                .build();
        EnforcementDiscrepancyEntity saved = discrepancyRepository.save(created);
        recordAudit(saved.getId(), "DETECTED", null, DiscrepancyLifecycleState.DETECTED.name(),
                actor == null ? "PARITY_ENGINE" : actor, "Detected " + classification + " severity=" + severity);
        emitDiscrepancyOutbox("DECISION_DISCREPANCY_DETECTED", saved);
        return saved;
    }

    @Transactional
    public EnforcementDiscrepancyEntity assignOwner(String id, String ownerId, String actor) {
        EnforcementDiscrepancyEntity entity = requireDiscrepancy(id);
        entity.setOwnerId(ownerId);
        if (DiscrepancyLifecycleState.DETECTED.name().equals(entity.getLifecycleState())) {
            String prev = entity.getLifecycleState();
            entity.setLifecycleState(DiscrepancyLifecycleState.TRIAGED.name());
            recordAudit(id, "ASSIGN_AND_TRIAGE", prev, entity.getLifecycleState(), actor, "Assigned to " + ownerId);
        } else {
            recordAudit(id, "ASSIGN", entity.getLifecycleState(), entity.getLifecycleState(), actor, "Reassigned to " + ownerId);
        }
        entity.setUpdatedAt(Instant.now());
        return discrepancyRepository.save(entity);
    }

    @Transactional
    public EnforcementDiscrepancyEntity updateRemediation(String id, DiscrepancyLifecycleState nextState, String evidence, String actor) {
        EnforcementDiscrepancyEntity entity = requireDiscrepancy(id);
        if (nextState == DiscrepancyLifecycleState.APPROVED_INTENTIONAL_DIFFERENCE) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ENFORCEMENT_TRANSITION_FORBIDDEN,
                    "Use intentional difference governance endpoint");
        }
        if (nextState == DiscrepancyLifecycleState.VERIFIED
                && (evidence == null || evidence.isBlank())
                && (entity.getRemediationEvidence() == null || entity.getRemediationEvidence().isBlank())) {
            throw PolicyEnforcementException.badRequest(ErrorCode.VALIDATION_ERROR,
                    "Regression verification evidence is required before marking VERIFIED");
        }
        String prev = entity.getLifecycleState();
        entity.setLifecycleState(nextState.name());
        if (evidence != null && !evidence.isBlank()) {
            entity.setRemediationEvidence(evidence.trim());
        }
        entity.setUpdatedAt(Instant.now());
        EnforcementDiscrepancyEntity saved = discrepancyRepository.save(entity);
        recordAudit(id, "STATUS_CHANGE", prev, nextState.name(), actor, evidence == null ? "Lifecycle updated" : evidence);
        if (nextState == DiscrepancyLifecycleState.VERIFIED) {
            emitDiscrepancyOutbox("SECURITY_DISCREPANCY_VERIFIED", saved);
        }
        return saved;
    }

    @Transactional
    public EnforcementDiscrepancyEntity approveIntentionalDifference(String id, String justification, String actor) {
        EnforcementDiscrepancyEntity entity = requireDiscrepancy(id);
        if (MANDATORY_SECURITY_CLASSIFICATIONS.contains(entity.getClassification())
                || DiscrepancySeverity.CRITICAL.name().equals(entity.getSeverity())) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ENFORCEMENT_SECURITY_GATE_FAILED,
                    "Mandatory security violations cannot be waived as intentional differences");
        }
        if (justification == null || justification.isBlank()) {
            throw PolicyEnforcementException.badRequest(ErrorCode.VALIDATION_ERROR, "Intentional difference justification is required");
        }
        String prev = entity.getLifecycleState();
        entity.setLifecycleState(DiscrepancyLifecycleState.APPROVED_INTENTIONAL_DIFFERENCE.name());
        entity.setIntentionalApprovalActor(actor);
        entity.setIntentionalJustification(justification.trim());
        entity.setUpdatedAt(Instant.now());
        EnforcementDiscrepancyEntity saved = discrepancyRepository.save(entity);
        recordAudit(id, "INTENTIONAL_DIFFERENCE_APPROVED", prev, saved.getLifecycleState(), actor, justification.trim());
        return saved;
    }

    @Transactional(readOnly = true)
    public List<EnforcementDiscrepancyEntity> listDiscrepancies(String domainId, Long companyId) {
        if (domainId != null && !domainId.isBlank()) {
            if (companyId != null) {
                return discrepancyRepository.findByDomainIdAndCompanyIdOrderByUpdatedAtDescIdDesc(domainId, companyId);
            }
            return discrepancyRepository.findByDomainIdOrderByUpdatedAtDescIdDesc(domainId);
        }
        if (companyId != null) {
            return discrepancyRepository.findByCompanyIdOrderByUpdatedAtDescIdDesc(companyId);
        }
        return discrepancyRepository.findAllByOrderByUpdatedAtDescIdDesc();
    }

    @Transactional(readOnly = true)
    public EnforcementDiscrepancyEntity requireDiscrepancy(String id) {
        return discrepancyRepository.findById(id)
                .orElseThrow(() -> PolicyEnforcementException.badRequest(ErrorCode.DISCREPANCY_NOT_FOUND,
                        "Enforcement discrepancy not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<DiscrepancyAuditEntity> history(String discrepancyId) {
        return auditRepository.findByDiscrepancyIdOrderByCreatedAtDescIdDesc(discrepancyId);
    }

    @Transactional(readOnly = true)
    public long countUnresolvedSecurityBlockers(String domainId) {
        if (domainId == null || domainId.isBlank()) {
            return discrepancyRepository.countBySeverityAndLifecycleStateNotIn("CRITICAL", CLOSED_STATES)
                    + discrepancyRepository.countBySeverityAndLifecycleStateNotIn("HIGH", CLOSED_STATES);
        }
        return discrepancyRepository.countByDomainIdAndSeverityAndLifecycleStateNotIn(domainId, "CRITICAL", CLOSED_STATES)
                + discrepancyRepository.countByDomainIdAndSeverityAndLifecycleStateNotIn(domainId, "HIGH", CLOSED_STATES);
    }

    @Transactional(readOnly = true)
    public long countUnresolvedSecurityBlockers(String domainId, Long companyId) {
        if (companyId == null) {
            return countUnresolvedSecurityBlockers(domainId);
        }
        if (domainId == null || domainId.isBlank()) {
            return discrepancyRepository.countByCompanyIdAndSeverityAndLifecycleStateNotIn(companyId, "CRITICAL", CLOSED_STATES)
                    + discrepancyRepository.countByCompanyIdAndSeverityAndLifecycleStateNotIn(companyId, "HIGH", CLOSED_STATES);
        }
        return discrepancyRepository.countByDomainIdAndCompanyIdAndSeverityAndLifecycleStateNotIn(domainId, companyId, "CRITICAL", CLOSED_STATES)
                + discrepancyRepository.countByDomainIdAndCompanyIdAndSeverityAndLifecycleStateNotIn(domainId, companyId, "HIGH", CLOSED_STATES);
    }

    private void recordAudit(String discrepancyId, String action, String prev, String next, String actor, String details) {
        auditRepository.save(DiscrepancyAuditEntity.builder()
                .discrepancyId(discrepancyId)
                .action(action)
                .previousState(prev)
                .nextState(next)
                .actor(actor == null ? "SYSTEM" : actor)
                .details(details)
                .createdAt(Instant.now())
                .build());
    }

    private void emitDiscrepancyOutbox(String eventType, EnforcementDiscrepancyEntity entity) {
        outboxEvents.save(ProcessingOutboxEventEntity.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .aggregateType("ENFORCEMENT_DISCREPANCY")
                .aggregateId(entity.getId())
                .payloadJson(toJson(Map.of(
                        "discrepancyId", entity.getId(),
                        "domainId", entity.getDomainId(),
                        "severity", entity.getSeverity(),
                        "classification", entity.getClassification(),
                        "state", entity.getLifecycleState())))
                .status("PENDING")
                .createdAt(Instant.now())
                .build());
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Discrepancy JSON serialization failed", ex);
        }
    }
}
