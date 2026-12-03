package com.hyrrapp.common.policy.enforcement.async;

import com.hyrrapp.common.contextauth.ContextualAuthorizationModels.Assurance;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.policy.enforcement.PolicyEnforcementException;
import com.hyrrapp.common.policy.enforcement.context.TrustedContextResolutionService;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementRequest;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ExecutionMode;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.RevisionType;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.TrustedContext;
import com.hyrrapp.common.policy.enforcement.pep.CanonicalPolicyEnforcementPoint;
import com.hyrrapp.common.policy.enforcement.revision.SecurityRevisionService;
import com.hyrrapp.common.processing.entity.ProcessingConsumerInboxEntity;
import com.hyrrapp.common.processing.repository.ProcessingConsumerInboxRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.CONTRACT_VERSION;

/**
 * Asynchronous Background Worker, Scheduled Task & Event Consumer Authorization Enforcer (Part Q).
 * Revalidates execution-time authority for delayed jobs, rejects revoked initiators,
 * enforces ProcessingConsumerInbox idempotency, and prevents out-of-order stale events
 * from restoring revoked authority.
 */
@Service
@RequiredArgsConstructor
public class WorkerAuthorizationEnforcer {

    private static final Set<String> APPROVED_SYSTEM_WORKERS = Set.of(
            "hyrrapp-worker", "hyrrapp-scheduler", "hyrrapp-outbox-relay", "hyrrapp-assignment-expiration"
    );

    private final TrustedContextResolutionService contextResolver;
    private final CanonicalPolicyEnforcementPoint pep;
    private final SecurityRevisionService revisionService;
    private final ProcessingConsumerInboxRepository consumerInboxRepository;

    public record AsyncExecutionContext(
            String workerIdentity,
            boolean independentSystemOperation,
            Long initiatorPrincipalId,
            Long tenantId,
            String domainId,
            String resourceType,
            String resourceId,
            String action,
            String canonicalPermission,
            long enqueueSecurityRevision,
            String correlationId
    ) { }

    public void authorizeWorkerExecution(AsyncExecutionContext exec, Boolean legacyAuthorized) {
        if (exec == null || exec.workerIdentity() == null || !APPROVED_SYSTEM_WORKERS.contains(exec.workerIdentity())) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED,
                    "Unverified or unauthorized background worker identity");
        }
        if (exec.independentSystemOperation()) {
            if (exec.tenantId() != null && exec.tenantId() <= 0) {
                throw PolicyEnforcementException.badRequest(ErrorCode.AUTHORIZATION_CONTEXT_INVALID,
                        "Invalid tenant ID for system job");
            }
            return;
        }
        if (exec.initiatorPrincipalId() == null) {
            throw PolicyEnforcementException.forbidden(ErrorCode.AUTHORIZATION_CONTEXT_INCOMPLETE,
                    "Delegated background job requires verified initiator principal");
        }

        // Execution-time revalidation: reject jobs if initiator was disabled, locked, deleted,
        // or removed from tenant after enqueue time.
        EnforcementRequest req = new EnforcementRequest(
                UUID.randomUUID().toString(),
                exec.correlationId() != null ? exec.correlationId() : UUID.randomUUID().toString(),
                exec.initiatorPrincipalId(),
                exec.initiatorPrincipalId(),
                exec.workerIdentity(),
                null,
                Assurance.PASSWORD,
                exec.tenantId(),
                exec.tenantId(),
                null,
                exec.domainId(),
                "ep:" + exec.domainId() + ":worker:" + exec.action(),
                exec.resourceType(),
                exec.resourceId(),
                null,
                exec.action(),
                exec.canonicalPermission(),
                Map.of("executionChannel", "BACKGROUND_WORKER"),
                null,
                null,
                ExecutionMode.AUTHORITATIVE,
                CONTRACT_VERSION,
                "OPERATIONAL",
                false,
                false,
                Boolean.TRUE.equals(legacyAuthorized)
        );

        TrustedContext currentContext = contextResolver.resolve(req, 0L);
        if (!currentContext.complete() || !currentContext.principal().accountEligible()) {
            throw PolicyEnforcementException.forbidden(ErrorCode.AUTHORIZATION_CONTEXT_INVALID,
                    "Initiator authority revoked or ineligible at job execution time");
        }
        if (exec.enqueueSecurityRevision() > 0) {
            long currentAssignmentRev = revisionService.currentRevision(
                    RevisionType.ASSIGNMENT, exec.tenantId(), exec.initiatorPrincipalId());
            if (currentAssignmentRev > exec.enqueueSecurityRevision()) {
                throw PolicyEnforcementException.forbidden(ErrorCode.AUTHORIZATION_DECISION_STALE,
                        "Initiator access changed since enqueue; reauthorization required");
            }
        }
        pep.enforce(req, legacyAuthorized);
    }

    @Transactional
    public boolean acceptIdempotentSecurityEvent(
            String consumerName,
            String eventId,
            String eventType,
            RevisionType revisionType,
            Long tenantId,
            Long principalId,
            long eventRevision) {
        if (consumerName == null || eventId == null || eventId.isBlank()) {
            throw PolicyEnforcementException.badRequest(ErrorCode.VALIDATION_ERROR, "Consumer and eventId are required");
        }
        String handlerName = (eventType == null || eventType.isBlank()) ? "IAM_SECURITY_EVENT" : eventType;
        if (consumerInboxRepository.findByConsumerIdAndEventIdAndHandlerName(consumerName, eventId, handlerName).isPresent()) {
            return false; // Duplicate event safely deduplicated
        }
        if (revisionType != null) {
            // Reject out-of-order / delayed events carrying older revisions
            revisionService.acceptMonotonicUpdate(revisionType, tenantId, principalId, eventRevision, consumerName);
        }
        consumerInboxRepository.save(ProcessingConsumerInboxEntity.builder()
                .consumerId(consumerName)
                .eventId(eventId)
                .handlerName(handlerName)
                .tenantId(tenantId)
                .status("COMPLETED")
                .processedAt(Instant.now())
                .build());
        return true;
    }
}
