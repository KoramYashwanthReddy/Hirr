package com.hyrrapp.common.fieldauth;

import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;

import java.time.Instant;
import java.util.List;

/**
 * Versioned vocabulary for field security.  It deliberately consumes the
 * canonical permission decision; it is not an independent authorization
 * authority.
 */
public final class FieldAuthorizationModels {
    private FieldAuthorizationModels() { }

    public enum Operation { READ, WRITE, CLEAR, SEARCH, FILTER, SORT, AGGREGATE, EXPORT, DOWNLOAD, REVEAL }
    public enum Sensitivity { PUBLIC, INTERNAL, CONFIDENTIAL, RESTRICTED, SECRET }
    public enum Ownership { SUBJECT, TENANT, PLATFORM, SERVER, WORKFLOW }
    public enum Disclosure { OMIT, MASK, DISCLOSE }
    public enum MaskingProfile { NONE, REDACT, EMAIL, PHONE, IDENTIFIER, FINANCIAL }

    public record FieldDefinition(
            String resourceType,
            String path,
            Sensitivity sensitivity,
            Ownership ownership,
            MaskingProfile maskingProfile,
            List<Operation> operations,
            boolean exportable,
            boolean searchable) {
        public String identifier() {
            return resourceType + "." + path;
        }

        public boolean supports(Operation operation) {
            return operations != null && operations.contains(operation)
                    && (operation != Operation.EXPORT || exportable)
                    && (operation != Operation.SEARCH || searchable);
        }
    }

    public record FieldAuthorizationRequest(
            Long principalId,
            Long tenantId,
            String resourceType,
            String resourceId,
            String fieldPath,
            Operation operation,
            boolean resourceAuthorized,
            CanonicalSecurityContracts.DecisionOutcome permissionOutcome,
            boolean rawRevelationApproved,
            String correlationId) { }

    public record FieldAuthorizationDecision(
            boolean permitted,
            Disclosure disclosure,
            String reasonCode,
            FieldDefinition field,
            String correlationId,
            Instant evaluatedAt) { }
}
