package com.hyrrapp.search.validation;

import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchDocumentId;
import com.hyrrapp.search.document.SearchEntityMetadata;
import com.hyrrapp.search.document.SearchEntityRegistry;
import com.hyrrapp.search.document.SearchEntityType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Validates canonical search document envelope structure, required fields, and type invariants.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CanonicalSchemaValidator {

    private final SearchEntityRegistry entityRegistry;

    /**
     * Validates a canonical document envelope against its approved schema invariants.
     */
    public List<ValidationFinding> validateDocument(String runId, SearchDocumentEnvelope doc, String targetIndex) {
        List<ValidationFinding> findings = new ArrayList<>();
        if (doc == null) {
            findings.add(ValidationFinding.builder()
                    .findingId(UUID.randomUUID().toString())
                    .runId(runId)
                    .ruleId("RULE_SCHEMA_NULL_DOCUMENT")
                    .indexName(targetIndex)
                    .severity(ValidationSeverity.CRITICAL)
                    .category(ValidationCategory.SCHEMA)
                    .expectedStatus("VALID_DOCUMENT_ENVELOPE")
                    .actualStatus("NULL_DOCUMENT")
                    .details("Encountered null SearchDocumentEnvelope during validation")
                    .remediationRecommendation("Ensure entity converter produces a valid SearchDocumentEnvelope")
                    .detectedAt(LocalDateTime.now())
                    .build());
            return findings;
        }

        SearchEntityType entityType = doc.getEntityType();
        Long sourceId = doc.getSourceId();

        // 1. Entity Type Invariant
        if (entityType == null) {
            findings.add(ValidationFinding.builder()
                    .findingId(UUID.randomUUID().toString())
                    .runId(runId)
                    .ruleId("RULE_SCHEMA_MISSING_ENTITY_TYPE")
                    .sourceId(sourceId)
                    .indexName(targetIndex)
                    .severity(ValidationSeverity.CRITICAL)
                    .category(ValidationCategory.SCHEMA)
                    .expectedStatus("VALID_ENTITY_TYPE")
                    .actualStatus("NULL")
                    .details("SearchDocumentEnvelope.entityType must not be null")
                    .remediationRecommendation("Populate canonical entityType on envelope")
                    .detectedAt(LocalDateTime.now())
                    .build());
        }

        // 2. Source ID Invariant
        if (sourceId == null || sourceId <= 0) {
            findings.add(ValidationFinding.builder()
                    .findingId(UUID.randomUUID().toString())
                    .runId(runId)
                    .ruleId("RULE_SCHEMA_INVALID_SOURCE_ID")
                    .entityType(entityType)
                    .sourceId(sourceId)
                    .indexName(targetIndex)
                    .severity(ValidationSeverity.CRITICAL)
                    .category(ValidationCategory.SCHEMA)
                    .expectedStatus("POSITIVE_SOURCE_ID")
                    .actualStatus(String.valueOf(sourceId))
                    .details("SearchDocumentEnvelope.sourceId must be positive integer")
                    .remediationRecommendation("Supply valid authoritative source ID")
                    .detectedAt(LocalDateTime.now())
                    .build());
        }

        // 3. Document ID Determinism
        if (entityType != null && sourceId != null && sourceId > 0) {
            String expectedId = SearchDocumentId.of(entityType, sourceId).getValue();
            if (doc.getId() == null || !expectedId.equalsIgnoreCase(doc.getId().trim())) {
                findings.add(ValidationFinding.builder()
                        .findingId(UUID.randomUUID().toString())
                        .runId(runId)
                        .ruleId("RULE_IDENTITY_DETERMINISTIC_ID_MISMATCH")
                        .entityType(entityType)
                        .sourceId(sourceId)
                        .indexName(targetIndex)
                        .severity(ValidationSeverity.HIGH)
                        .category(ValidationCategory.IDENTITY)
                        .expectedStatus(expectedId)
                        .actualStatus(doc.getId())
                        .details(String.format("Document ID '%s' does not match deterministic ID format '%s'", doc.getId(), expectedId))
                        .remediationRecommendation("Use canonical SearchDocumentId.of(entityType, sourceId)")
                        .detectedAt(LocalDateTime.now())
                        .build());
            }
        }

        // 4. Schema Version Invariant
        if (doc.getSchemaVersion() < 1) {
            findings.add(ValidationFinding.builder()
                    .findingId(UUID.randomUUID().toString())
                    .runId(runId)
                    .ruleId("RULE_SCHEMA_INVALID_VERSION")
                    .entityType(entityType)
                    .sourceId(sourceId)
                    .indexName(targetIndex)
                    .severity(ValidationSeverity.MEDIUM)
                    .category(ValidationCategory.SCHEMA)
                    .expectedStatus(">= 1")
                    .actualStatus(String.valueOf(doc.getSchemaVersion()))
                    .details("schemaVersion must be >= 1")
                    .remediationRecommendation("Set valid schema version matching canonical definition")
                    .detectedAt(LocalDateTime.now())
                    .build());
        }

        // 5. Title Invariant
        if (doc.getTitle() == null || doc.getTitle().isBlank()) {
            findings.add(ValidationFinding.builder()
                    .findingId(UUID.randomUUID().toString())
                    .runId(runId)
                    .ruleId("RULE_SCHEMA_MISSING_TITLE")
                    .entityType(entityType)
                    .sourceId(sourceId)
                    .fieldName("title")
                    .indexName(targetIndex)
                    .severity(ValidationSeverity.HIGH)
                    .category(ValidationCategory.SCHEMA)
                    .expectedStatus("NON_BLANK_TITLE")
                    .actualStatus("BLANK_OR_NULL")
                    .details("SearchDocumentEnvelope.title must not be null or blank")
                    .remediationRecommendation("Ensure source entity provides a searchable title/name")
                    .detectedAt(LocalDateTime.now())
                    .build());
        }

        // 6. Domain-specific Required Field Checks
        validateDomainRequiredFields(runId, doc, targetIndex, findings);

        return findings;
    }

    private void validateDomainRequiredFields(
            String runId,
            SearchDocumentEnvelope doc,
            String targetIndex,
            List<ValidationFinding> findings) {

        SearchEntityType type = doc.getEntityType();
        if (type == null) return;

        Map<String, Object> attrs = doc.getAttributes();

        switch (type) {
            case JOB -> {
                if (doc.getCompanyId() == null || doc.getCompanyId() <= 0) {
                    addMissingRequiredFieldFinding(runId, doc, targetIndex, "companyId", findings, ValidationSeverity.HIGH);
                }
                if (!attrs.containsKey("companyName") || attrs.get("companyName") == null) {
                    addMissingRequiredFieldFinding(runId, doc, targetIndex, "companyName", findings, ValidationSeverity.MEDIUM);
                }
                if (!attrs.containsKey("status") || attrs.get("status") == null) {
                    addMissingRequiredFieldFinding(runId, doc, targetIndex, "status", findings, ValidationSeverity.MEDIUM);
                }
            }
            case CANDIDATE -> {
                if (!attrs.containsKey("fullName") || attrs.get("fullName") == null) {
                    addMissingRequiredFieldFinding(runId, doc, targetIndex, "fullName", findings, ValidationSeverity.MEDIUM);
                }
                if (!attrs.containsKey("headline") || attrs.get("headline") == null) {
                    addMissingRequiredFieldFinding(runId, doc, targetIndex, "headline", findings, ValidationSeverity.LOW);
                }
            }
            case COMPANY -> {
                if (!attrs.containsKey("name") || attrs.get("name") == null) {
                    addMissingRequiredFieldFinding(runId, doc, targetIndex, "name", findings, ValidationSeverity.HIGH);
                }
            }
            case DOCUMENT -> {
                if (doc.getCompanyId() == null || doc.getCompanyId() <= 0) {
                    addMissingRequiredFieldFinding(runId, doc, targetIndex, "companyId", findings, ValidationSeverity.HIGH);
                }
                if (!attrs.containsKey("documentCategory") || attrs.get("documentCategory") == null) {
                    addMissingRequiredFieldFinding(runId, doc, targetIndex, "documentCategory", findings, ValidationSeverity.MEDIUM);
                }
            }
        }
    }

    private void addMissingRequiredFieldFinding(
            String runId,
            SearchDocumentEnvelope doc,
            String targetIndex,
            String fieldName,
            List<ValidationFinding> findings,
            ValidationSeverity severity) {

        findings.add(ValidationFinding.builder()
                .findingId(UUID.randomUUID().toString())
                .runId(runId)
                .ruleId("RULE_SCHEMA_REQUIRED_FIELD_MISSING")
                .entityType(doc.getEntityType())
                .sourceId(doc.getSourceId())
                .indexName(targetIndex)
                .fieldName(fieldName)
                .severity(severity)
                .category(ValidationCategory.SCHEMA)
                .expectedStatus("PRESENT")
                .actualStatus("MISSING")
                .details(String.format("Required canonical field '%s' is missing from document envelope", fieldName))
                .remediationRecommendation("Update entity mapper to populate required attribute " + fieldName)
                .detectedAt(LocalDateTime.now())
                .build());
    }
}

