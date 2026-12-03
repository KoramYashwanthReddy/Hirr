package com.hyrrapp.common.policy.enforcement.revision;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.policy.enforcement.PolicyEnforcementException;
import com.hyrrapp.common.policy.enforcement.entity.SecurityRevisionEntity;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.RevisionType;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.SecurityRevisions;
import com.hyrrapp.common.policy.enforcement.repository.SecurityRevisionRepository;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Manages monotonic distributed security revisions across identity, session, role,
 * permission, assignment, tenant, resource, relationship, attribute, policy, and adapter scopes.
 */
@Service
@RequiredArgsConstructor
public class SecurityRevisionService {

    private final SecurityRevisionRepository revisions;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final ObjectMapper objectMapper;

    @Transactional
    public long incrementRevision(RevisionType type, Long tenantId, Long principalId, String actor) {
        String key = scopeKey(type, tenantId, principalId);
        SecurityRevisionEntity entity = revisions.findByRevisionScopeKey(key)
                .orElseGet(() -> SecurityRevisionEntity.builder()
                        .revisionScopeKey(key)
                        .revisionType(type.name())
                        .tenantId(tenantId)
                        .principalId(principalId)
                        .currentRevision(0L)
                        .updatedBy(actor == null ? "SYSTEM" : actor)
                        .build());
        entity.setCurrentRevision(entity.getCurrentRevision() + 1);
        entity.setUpdatedBy(actor == null ? "SYSTEM" : actor);
        entity.setUpdatedAt(Instant.now());
        SecurityRevisionEntity saved = revisions.save(entity);
        emitInvalidationEvent(type, tenantId, principalId, saved.getCurrentRevision());
        return saved.getCurrentRevision();
    }

    @Transactional
    public long acceptMonotonicUpdate(RevisionType type, Long tenantId, Long principalId, long incomingRevision, String actor) {
        String key = scopeKey(type, tenantId, principalId);
        SecurityRevisionEntity entity = revisions.findByRevisionScopeKey(key).orElse(null);
        long current = entity == null ? 0L : entity.getCurrentRevision();
        if (incomingRevision <= current) {
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_REVISION_STALE,
                    "Stale or out-of-order security revision rejected for " + key
                            + " (incoming=" + incomingRevision + ", current=" + current + ")");
        }
        SecurityRevisionEntity updated = entity != null ? entity : SecurityRevisionEntity.builder()
                .revisionScopeKey(key)
                .revisionType(type.name())
                .tenantId(tenantId)
                .principalId(principalId)
                .build();
        updated.setCurrentRevision(incomingRevision);
        updated.setUpdatedBy(actor == null ? "SYSTEM" : actor);
        updated.setUpdatedAt(Instant.now());
        return revisions.save(updated).getCurrentRevision();
    }

    @Transactional(readOnly = true)
    public long currentRevision(RevisionType type, Long tenantId, Long principalId) {
        return revisions.findByRevisionScopeKey(scopeKey(type, tenantId, principalId))
                .map(SecurityRevisionEntity::getCurrentRevision)
                .orElse(1L);
    }

    @Transactional(readOnly = true)
    public SecurityRevisions resolveSnapshot(Long principalId, Long tenantId, String domainId, long policyRevision) {
        long identityRev = currentRevision(RevisionType.IDENTITY, null, principalId);
        long sessionRev = currentRevision(RevisionType.SESSION, null, principalId);
        long roleRev = currentRevision(RevisionType.ROLE, tenantId, null);
        long permissionRev = currentRevision(RevisionType.PERMISSION, tenantId, null);
        long assignmentRev = currentRevision(RevisionType.ASSIGNMENT, tenantId, principalId);
        long tenantRev = currentRevision(RevisionType.TENANT, tenantId, null);
        long resourceRev = currentRevision(RevisionType.RESOURCE, tenantId, null);
        long relationshipRev = currentRevision(RevisionType.RELATIONSHIP, tenantId, principalId);
        long attributeRev = currentRevision(RevisionType.ATTRIBUTE, tenantId, principalId);
        long adapterRev = domainId == null ? 1L : revisions.findByRevisionScopeKey("ADAPTER:" + domainId)
                .map(SecurityRevisionEntity::getCurrentRevision).orElse(1L);
        return new SecurityRevisions(identityRev, sessionRev, roleRev, permissionRev, assignmentRev,
                tenantRev, resourceRev, relationshipRev, attributeRev, policyRevision, adapterRev);
    }

    public boolean isFresh(SecurityRevisions expected, SecurityRevisions actual) {
        if (expected == null) {
            return true;
        }
        if (actual == null) {
            return false;
        }
        return expected.identityRevision() >= actual.identityRevision()
                && expected.sessionRevision() >= actual.sessionRevision()
                && expected.roleRevision() >= actual.roleRevision()
                && expected.permissionRevision() >= actual.permissionRevision()
                && expected.assignmentRevision() >= actual.assignmentRevision()
                && expected.tenantRevision() >= actual.tenantRevision()
                && expected.resourceRevision() >= actual.resourceRevision()
                && expected.relationshipRevision() >= actual.relationshipRevision()
                && expected.attributeRevision() >= actual.attributeRevision()
                && expected.policyRevision() >= actual.policyRevision()
                && expected.adapterRevision() >= actual.adapterRevision();
    }

    public String scopeKey(RevisionType type, Long tenantId, Long principalId) {
        return type.name() + ":t=" + (tenantId == null ? "PLATFORM" : tenantId)
                + ":p=" + (principalId == null ? "ALL" : principalId);
    }

    private void emitInvalidationEvent(RevisionType type, Long tenantId, Long principalId, long newRevision) {
        try {
            String payload = objectMapper.writeValueAsString(Map.of(
                    "revisionType", type.name(),
                    "tenantId", tenantId == null ? "PLATFORM" : tenantId,
                    "principalId", principalId == null ? "ALL" : principalId,
                    "newRevision", newRevision,
                    "occurredAt", Instant.now().toString()
            ));
            outboxEvents.save(ProcessingOutboxEventEntity.builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("AUTHORIZATION_REVISION_INVALIDATED")
                    .aggregateType("IAM_SECURITY_REVISION")
                    .aggregateId(scopeKey(type, tenantId, principalId))
                    .payloadJson(payload)
                    .status("PENDING")
                    .createdAt(Instant.now())
                    .build());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize security revision outbox payload", ex);
        }
    }
}
