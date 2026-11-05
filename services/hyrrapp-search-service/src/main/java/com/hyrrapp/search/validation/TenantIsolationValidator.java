package com.hyrrapp.search.validation;

import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Validates multi-tenant boundaries, tenant metadata consistency, and approved index routing.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TenantIsolationValidator {

    private final CanonicalIndexRegistry indexRegistry;

    /**
     * Validates tenant isolation invariants for a document envelope against expected domain and tenant scope.
     */
    public List<ValidationFinding> validateTenantIsolation(
            String runId,
            SearchDocumentEnvelope doc,
            IndexFamily family,
            Long expectedTenantId,
            String targetIndex) {

        List<ValidationFinding> findings = new ArrayList<>();
        if (doc == null || family == null) return findings;

        // 1. Tenant Scoping Requirement
        if (family.isTenantScoped()) {
            Long companyId = doc.getCompanyId();
            if (companyId == null || companyId <= 0) {
                findings.add(ValidationFinding.builder()
                        .findingId(UUID.randomUUID().toString())
                        .runId(runId)
                        .ruleId("RULE_TENANT_MISSING_TENANT_ID")
                        .entityType(doc.getEntityType())
                        .sourceId(doc.getSourceId())
                        .indexName(targetIndex)
                        .severity(ValidationSeverity.CRITICAL)
                        .category(ValidationCategory.TENANT_ISOLATION)
                        .expectedStatus("POSITIVE_TENANT_ID")
                        .actualStatus("NULL_OR_ZERO")
                        .details(String.format("Domain [%s] is tenant-scoped but document has missing or zero companyId", family))
                        .remediationRecommendation("Ensure source entity associates with a valid company/tenant ID")
                        .detectedAt(LocalDateTime.now())
                        .build());
            } else if (expectedTenantId != null && !companyId.equals(expectedTenantId)) {
                findings.add(ValidationFinding.builder()
                        .findingId(UUID.randomUUID().toString())
                        .runId(runId)
                        .ruleId("RULE_TENANT_ISOLATION_MISMATCH")
                        .entityType(doc.getEntityType())
                        .sourceId(doc.getSourceId())
                        .indexName(targetIndex)
                        .severity(ValidationSeverity.CRITICAL)
                        .category(ValidationCategory.TENANT_ISOLATION)
                        .expectedStatus(String.valueOf(expectedTenantId))
                        .actualStatus(String.valueOf(companyId))
                        .details(String.format("Cross-tenant leakage: document companyId [%d] does not match expected tenant [%d]", companyId, expectedTenantId))
                        .remediationRecommendation("Quarantine document and purge from incorrect tenant search scope immediately")
                        .detectedAt(LocalDateTime.now())
                        .build());
            }
        }

        // 2. Index Routing Verification
        try {
            IndexFamily resolvedFamily = indexRegistry.resolveTarget(targetIndex);
            if (resolvedFamily != family) {
                findings.add(ValidationFinding.builder()
                        .findingId(UUID.randomUUID().toString())
                        .runId(runId)
                        .ruleId("RULE_TENANT_INDEX_ROUTING_MISMATCH")
                        .entityType(doc.getEntityType())
                        .sourceId(doc.getSourceId())
                        .indexName(targetIndex)
                        .severity(ValidationSeverity.CRITICAL)
                        .category(ValidationCategory.TENANT_ISOLATION)
                        .expectedStatus(family.getWriteAlias())
                        .actualStatus(targetIndex)
                        .details(String.format("Document routed to index [%s] intended for domain [%s]", targetIndex, resolvedFamily))
                        .remediationRecommendation("Reroute document to canonical write alias " + family.getWriteAlias())
                        .detectedAt(LocalDateTime.now())
                        .build());
            }
        } catch (IllegalArgumentException e) {
            findings.add(ValidationFinding.builder()
                    .findingId(UUID.randomUUID().toString())
                    .runId(runId)
                    .ruleId("RULE_TENANT_UNAPPROVED_INDEX_TARGET")
                    .entityType(doc.getEntityType())
                    .sourceId(doc.getSourceId())
                    .indexName(targetIndex)
                    .severity(ValidationSeverity.CRITICAL)
                    .category(ValidationCategory.TENANT_ISOLATION)
                    .expectedStatus(family.getWriteAlias())
                    .actualStatus(targetIndex)
                    .details("Target index name is not approved in CanonicalIndexRegistry: " + e.getMessage())
                    .remediationRecommendation("Only use canonical aliases registered in CanonicalIndexRegistry")
                    .detectedAt(LocalDateTime.now())
                    .build());
        }

        return findings;
    }
}

