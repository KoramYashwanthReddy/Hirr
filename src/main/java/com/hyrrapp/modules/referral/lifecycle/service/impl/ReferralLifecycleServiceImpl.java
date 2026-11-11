package com.hyrrapp.modules.referral.lifecycle.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralConflictException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.lifecycle.dto.*;
import com.hyrrapp.modules.referral.lifecycle.entity.ReferralLifecycleHistoryEntity;
import com.hyrrapp.modules.referral.lifecycle.model.*;
import com.hyrrapp.modules.referral.lifecycle.registry.ReferralTransitionRegistry;
import com.hyrrapp.modules.referral.lifecycle.repository.ReferralLifecycleHistoryRepository;
import com.hyrrapp.modules.referral.lifecycle.service.ReferralLifecyclePrerequisiteEvaluator;
import com.hyrrapp.modules.referral.lifecycle.service.ReferralLifecycleService;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralLifecycleServiceImpl implements ReferralLifecycleService {

    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralLifecycleHistoryRepository historyRepository;
    private final ReferralTransitionRegistry transitionRegistry;
    private final ReferralLifecyclePrerequisiteEvaluator prerequisiteEvaluator;
    private final ObjectProvider<TransactionalOutboxService> outboxServiceProvider;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public ReferralLifecycleStateDto getLifecycleState(Long referralSubmissionId, UserPrincipal principal) {
        ReferralSubmissionEntity submission = loadSubmission(referralSubmissionId);
        verifyReadAccess(submission, principal);

        List<ReferralLifecycleHistoryEntity> history =
                historyRepository.findByReferralSubmissionIdOrderByOccurredAtDesc(referralSubmissionId);

        ReferralLifecycleHistoryEntity latest = history.isEmpty() ? null : history.getFirst();

        List<AvailableTransitionDto> permitted = getAvailableTransitions(referralSubmissionId, principal);

        return ReferralLifecycleStateDto.builder()
                .submissionId(submission.getId())
                .companyId(submission.getCompanyId())
                .currentState(submission.getLifecycleStatus())
                .isTerminal(submission.getLifecycleStatus().isTerminal())
                .version(submission.getVersion() != null ? submission.getVersion() : 0L)
                .lastTransitionAt(latest != null ? latest.getOccurredAt() : submission.getUpdatedAt())
                .lastTransitionId(latest != null ? latest.getTransitionId() : null)
                .lastTransitionReason(latest != null ? latest.getReason() : null)
                .permittedTransitions(permitted)
                .unresolvedPrerequisites(List.of())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvailableTransitionDto> getAvailableTransitions(Long referralSubmissionId, UserPrincipal principal) {
        ReferralSubmissionEntity submission = loadSubmission(referralSubmissionId);
        verifyReadAccess(submission, principal);

        ReferralLifecycleState currentState = submission.getLifecycleStatus();
        if (currentState.isTerminal()) {
            if (isAdmin(principal)) {
                return List.of(AvailableTransitionDto.builder()
                        .transitionId(ReferralTransitionId.TR_ADMIN_OVERRIDE)
                        .targetState(null)
                        .description("Administrative override to correct or reopen terminal referral")
                        .requiresReason(true)
                        .prerequisitesSatisfied(true)
                        .prerequisiteNotes("Admin privileges required")
                        .build());
            }
            return List.of();
        }

        List<ReferralTransitionDefinition> registered = transitionRegistry.findDefinitionsByFromState(currentState);
        List<AvailableTransitionDto> result = new ArrayList<>();

        for (ReferralTransitionDefinition def : registered) {
            boolean rolePermitted = isActorRolePermitted(def, submission, principal);
            if (!rolePermitted) continue;

            ReferralLifecyclePrerequisiteEvaluator.PrerequisiteEvaluationResult prereq =
                    prerequisiteEvaluator.evaluate(submission, def, "advisory_check", principal);

            result.add(AvailableTransitionDto.builder()
                    .transitionId(def.getTransitionId())
                    .targetState(def.getToState())
                    .description(def.getDescription())
                    .requiresReason(def.isRequiresReason())
                    .prerequisitesSatisfied(prereq.satisfied())
                    .prerequisiteNotes(prereq.failureReason())
                    .build());
        }

        return result;
    }

    @Override
    @Transactional
    public ReferralTransitionResultDto executeTransition(Long referralSubmissionId, ExecuteTransitionRequest request, UserPrincipal principal) {
        ReferralSubmissionEntity submission = loadSubmission(referralSubmissionId);
        verifyTransitionAccess(submission, principal);

        // 1. Idempotency Check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralLifecycleHistoryEntity> existing =
                    historyRepository.findByReferralSubmissionIdAndIdempotencyKey(referralSubmissionId, request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                ReferralLifecycleHistoryEntity h = existing.get();
                log.info("Returning idempotent cached transition result for referral {} key {}", referralSubmissionId, request.getIdempotencyKey());
                return ReferralTransitionResultDto.builder()
                        .submissionId(referralSubmissionId)
                        .previousState(h.getFromState())
                        .newState(h.getToState())
                        .transitionId(h.getTransitionId())
                        .version(submission.getVersion())
                        .occurredAt(h.getOccurredAt())
                        .correlationId(h.getCorrelationId())
                        .success(true)
                        .message("Idempotent duplicate request; returning prior transition result")
                        .build();
            }
        }

        // 2. Optimistic Concurrency Check
        if (request.getExpectedVersion() != null && !request.getExpectedVersion().equals(submission.getVersion())) {
            throw new ReferralConflictException(
                    "Referral state has been modified concurrently. Expected version: " +
                    request.getExpectedVersion() + ", actual version: " + submission.getVersion()
            );
        }

        ReferralLifecycleState currentState = submission.getLifecycleStatus();

        // 3. Terminal State Lock
        if (currentState.isTerminal()) {
            throw new ReferralValidationException(
                    "TERMINAL_STATE_LOCKED",
                    "Referral is in terminal state " + currentState + ". Ordinary transitions are disallowed. Use administrative override."
            );
        }

        // 4. Resolve Definition from Registry
        ReferralTransitionDefinition def = transitionRegistry.findDefinition(currentState, request.getTransitionId(), request.getTargetState())
                .orElseThrow(() -> new ReferralValidationException(
                        "INVALID_TRANSITION",
                        "No transition " + request.getTransitionId() + " is registered from state " + currentState +
                        (request.getTargetState() != null ? " to " + request.getTargetState() : "")
                ));

        // 5. Authorize Actor Role
        if (!isActorRolePermitted(def, submission, principal)) {
            throw new ReferralAccessDeniedException(
                    "Actor does not hold the required role for transition " + def.getTransitionId()
            );
        }

        // 6. Evaluate Business Prerequisites
        ReferralLifecyclePrerequisiteEvaluator.PrerequisiteEvaluationResult prereq =
                prerequisiteEvaluator.evaluate(submission, def, request.getReason(), principal);
        if (!prereq.satisfied()) {
            throw new ReferralValidationException(
                    prereq.validationCode().name(),
                    prereq.failureReason()
            );
        }

        // 7. Apply Transition State Update
        ReferralLifecycleState previousState = submission.getLifecycleStatus();
        ReferralLifecycleState newState = def.getToState();

        submission.setLifecycleStatus(newState);
        submission.setSubmissionStatus(newState.toLegacyStatus());
        if (newState == ReferralLifecycleState.DISQUALIFIED) {
            submission.setDisqualificationReason(request.getReason());
        }
        submission.setVersion(submission.getVersion() != null ? submission.getVersion() + 1 : 1L);
        ReferralSubmissionEntity saved = referralSubmissionRepository.save(submission);

        // 8. Persist Immutable Transition History
        String correlationId = UUID.randomUUID().toString();
        String actorRole = resolveActorRole(principal, submission);
        String metadataStr = null;
        if (request.getMetadata() != null) {
            try {
                metadataStr = objectMapper.writeValueAsString(request.getMetadata());
            } catch (Exception ignored) {}
        }

        ReferralLifecycleHistoryEntity historyRecord = ReferralLifecycleHistoryEntity.builder()
                .referralSubmissionId(saved.getId())
                .transitionId(def.getTransitionId())
                .fromState(previousState)
                .toState(newState)
                .actorUserId(principal != null ? principal.getId() : null)
                .actorRole(actorRole)
                .reason(request.getReason())
                .correlationId(correlationId)
                .idempotencyKey(request.getIdempotencyKey())
                .metadata(metadataStr)
                .occurredAt(LocalDateTime.now())
                .build();

        historyRepository.save(historyRecord);

        // 9. Emit Domain Outbox Event
        publishOutboxEvent(saved, previousState, newState, def.getTransitionId(), correlationId, principal);

        log.info("Referral {} transitioned from {} to {} via {} [actor={}]",
                saved.getId(), previousState, newState, def.getTransitionId(), actorRole);

        return ReferralTransitionResultDto.builder()
                .submissionId(saved.getId())
                .previousState(previousState)
                .newState(newState)
                .transitionId(def.getTransitionId())
                .version(saved.getVersion())
                .occurredAt(historyRecord.getOccurredAt())
                .correlationId(correlationId)
                .success(true)
                .message("Referral transitioned successfully to " + newState)
                .build();
    }

    @Override
    @Transactional
    public ReferralTransitionResultDto executeAdminOverride(Long referralSubmissionId, AdminLifecycleOverrideRequest request, UserPrincipal principal) {
        if (!isAdmin(principal)) {
            throw new ReferralAccessDeniedException("Platform administrator privileges required for lifecycle override");
        }

        ReferralSubmissionEntity submission = loadSubmission(referralSubmissionId);

        if (request.getExpectedVersion() != null && !request.getExpectedVersion().equals(submission.getVersion())) {
            throw new ReferralConflictException(
                    "Referral state has been modified concurrently. Expected version: " +
                    request.getExpectedVersion() + ", actual version: " + submission.getVersion()
            );
        }

        ReferralLifecycleState previousState = submission.getLifecycleStatus();
        ReferralLifecycleState newState = request.getTargetState();

        submission.setLifecycleStatus(newState);
        submission.setSubmissionStatus(newState.toLegacyStatus());
        submission.setVersion(submission.getVersion() != null ? submission.getVersion() + 1 : 1L);
        ReferralSubmissionEntity saved = referralSubmissionRepository.save(submission);

        String correlationId = UUID.randomUUID().toString();
        String metadataStr = null;
        if (request.getMetadata() != null) {
            try {
                metadataStr = objectMapper.writeValueAsString(request.getMetadata());
            } catch (Exception ignored) {}
        }

        ReferralLifecycleHistoryEntity historyRecord = ReferralLifecycleHistoryEntity.builder()
                .referralSubmissionId(saved.getId())
                .transitionId(ReferralTransitionId.TR_ADMIN_OVERRIDE)
                .fromState(previousState)
                .toState(newState)
                .actorUserId(principal != null ? principal.getId() : null)
                .actorRole("ADMIN")
                .reason(request.getReason())
                .correlationId(correlationId)
                .idempotencyKey(request.getIdempotencyKey())
                .metadata(metadataStr)
                .occurredAt(LocalDateTime.now())
                .build();

        historyRepository.save(historyRecord);

        publishOutboxEvent(saved, previousState, newState, ReferralTransitionId.TR_ADMIN_OVERRIDE, correlationId, principal);

        log.info("ADMIN OVERRIDE: Referral {} updated from {} to {} [reason={}]",
                saved.getId(), previousState, newState, request.getReason());

        return ReferralTransitionResultDto.builder()
                .submissionId(saved.getId())
                .previousState(previousState)
                .newState(newState)
                .transitionId(ReferralTransitionId.TR_ADMIN_OVERRIDE)
                .version(saved.getVersion())
                .occurredAt(historyRecord.getOccurredAt())
                .correlationId(correlationId)
                .success(true)
                .message("Administrative lifecycle override applied successfully")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralLifecycleHistoryDto> getTransitionHistory(Long referralSubmissionId, Pageable pageable, UserPrincipal principal) {
        ReferralSubmissionEntity submission = loadSubmission(referralSubmissionId);
        verifyReadAccess(submission, principal);

        return historyRepository.findByReferralSubmissionIdOrderByOccurredAtDesc(referralSubmissionId, pageable)
                .map(this::mapHistoryToDto);
    }

    private ReferralLifecycleHistoryDto mapHistoryToDto(ReferralLifecycleHistoryEntity e) {
        return ReferralLifecycleHistoryDto.builder()
                .id(e.getId())
                .referralSubmissionId(e.getReferralSubmissionId())
                .transitionId(e.getTransitionId())
                .fromState(e.getFromState())
                .toState(e.getToState())
                .actorUserId(e.getActorUserId())
                .actorRole(e.getActorRole())
                .reason(e.getReason())
                .correlationId(e.getCorrelationId())
                .idempotencyKey(e.getIdempotencyKey())
                .metadata(e.getMetadata())
                .occurredAt(e.getOccurredAt())
                .build();
    }

    private ReferralSubmissionEntity loadSubmission(Long submissionId) {
        return referralSubmissionRepository.findById(submissionId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found: " + submissionId));
    }

    private void verifyReadAccess(ReferralSubmissionEntity submission, UserPrincipal principal) {
        if (principal == null) return;
        if (isAdmin(principal)) return;

        // Tenant Check
        Long tenantCompanyId = TenantContextHolder.getTenantId();
        if (tenantCompanyId != null && !tenantCompanyId.equals(submission.getCompanyId())) {
            throw new ReferralAccessDeniedException("Cross-tenant access forbidden for referral: " + submission.getId());
        }

        // Recruiter for Company
        if (isRecruiter(principal)) return;

        // Referrer
        if (submission.getReferrerUserId() != null && submission.getReferrerUserId().equals(principal.getId())) return;

        // Candidate
        if (submission.getCandidateUserId() != null && submission.getCandidateUserId().equals(principal.getId())) return;
        if (submission.getCandidateEmail() != null && submission.getCandidateEmail().equalsIgnoreCase(principal.getEmail())) return;

        throw new ReferralAccessDeniedException("User is not authorized to access lifecycle for referral: " + submission.getId());
    }

    private void verifyTransitionAccess(ReferralSubmissionEntity submission, UserPrincipal principal) {
        verifyReadAccess(submission, principal);
    }

    private boolean isActorRolePermitted(ReferralTransitionDefinition def, ReferralSubmissionEntity submission, UserPrincipal principal) {
        if (principal == null) return def.getAllowedRoles().contains("ROLE_SYSTEM");
        if (isAdmin(principal)) return true;

        Set<String> allowed = def.getAllowedRoles();

        boolean isCand = (submission.getCandidateUserId() != null && submission.getCandidateUserId().equals(principal.getId())) ||
                         (submission.getCandidateEmail() != null && submission.getCandidateEmail().equalsIgnoreCase(principal.getEmail()));
        boolean isRef = submission.getReferrerUserId() != null && submission.getReferrerUserId().equals(principal.getId());
        boolean isRec = isRecruiter(principal);

        if (isCand && allowed.contains("ROLE_CANDIDATE")) return true;
        if (isRef && allowed.contains("ROLE_REFERRER")) return true;
        if (isRec && (allowed.contains("ROLE_RECRUITER") || allowed.contains("ROLE_COMPANY_ADMIN"))) return true;

        return false;
    }

    private String resolveActorRole(UserPrincipal principal, ReferralSubmissionEntity submission) {
        if (principal == null) return "SYSTEM";
        if (isAdmin(principal)) return "ADMIN";
        if (isRecruiter(principal)) return "RECRUITER";
        if (submission.getCandidateUserId() != null && submission.getCandidateUserId().equals(principal.getId())) return "CANDIDATE";
        if (submission.getReferrerUserId() != null && submission.getReferrerUserId().equals(principal.getId())) return "REFERRER";
        return "USER";
    }

    private boolean isAdmin(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN"));
    }

    private boolean isRecruiter(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_RECRUITER") || a.equals("ROLE_COMPANY_ADMIN") || a.equals("ROLE_HIRING_MANAGER"));
    }

    private void publishOutboxEvent(
            ReferralSubmissionEntity submission,
            ReferralLifecycleState previousState,
            ReferralLifecycleState newState,
            ReferralTransitionId transitionId,
            String correlationId,
            UserPrincipal principal
    ) {
        TransactionalOutboxService outboxService = outboxServiceProvider.getIfAvailable();
        if (outboxService == null) return;

        Map<String, Object> payload = new HashMap<>();
        payload.put("referralSubmissionId", submission.getId());
        payload.put("companyId", submission.getCompanyId());
        payload.put("jobId", submission.getJobId());
        payload.put("candidateUserId", submission.getCandidateUserId());
        payload.put("referrerUserId", submission.getReferrerUserId());
        payload.put("previousState", previousState.name());
        payload.put("newState", newState.name());
        payload.put("transitionId", transitionId.name());
        payload.put("version", submission.getVersion());
        payload.put("changedByUserId", principal != null ? principal.getId() : null);
        payload.put("occurredAt", Instant.now().toString());

        try {
            EventEnvelope envelope = EventEnvelope.builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("REFERRAL_LIFECYCLE_TRANSITIONED")
                    .aggregateType("REFERRAL")
                    .aggregateId(String.valueOf(submission.getId()))
                    .tenantId(submission.getCompanyId())
                    .correlationId(correlationId)
                    .payload(payload)
                    .occurredAt(Instant.now())
                    .build();
            outboxService.recordEnvelope(envelope);
        } catch (Exception ex) {
            log.warn("Could not record outbox envelope for referral {}: {}", submission.getId(), ex.getMessage());
        }
    }
}

