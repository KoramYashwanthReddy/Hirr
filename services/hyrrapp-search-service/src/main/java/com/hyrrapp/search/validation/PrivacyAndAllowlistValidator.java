package com.hyrrapp.search.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Validates privacy constraints, field allowlists, and protects against prohibited sensitive data exposure.
 */
@Slf4j
@Component
public class PrivacyAndAllowlistValidator {

    private static final Set<String> PROHIBITED_FIELD_TERMS = Set.of(
            "password",
            "passwd",
            "secret",
            "token",
            "credential",
            "auth_token",
            "apikey",
            "api_key",
            "ssn",
            "private_contact",
            "salary_offer_internal",
            "private_notes"
    );

    /**
     * Inspects a document envelope and its indexed attributes for prohibited fields and visibility leaks.
     */
    public List<ValidationFinding> validatePrivacy(
            String runId,
            SearchDocumentEnvelope doc,
            JsonNode indexedNode,
            String targetIndex) {

        List<ValidationFinding> findings = new ArrayList<>();
        if (doc == null) return findings;

        // 1. Prohibited Fields in Envelope Attributes
        if (doc.getAttributes() != null) {
            for (String key : doc.getAttributes().keySet()) {
                if (isProhibitedField(key)) {
                    findings.add(createProhibitedFieldFinding(runId, doc, targetIndex, key));
                }
            }
        }

        // 2. Prohibited Fields in Indexed OpenSearch Node
        if (indexedNode != null) {
            checkProhibitedFieldsInJson(runId, doc, targetIndex, indexedNode, findings);
        }

        // 3. Visibility and Privacy Constraints
        validateVisibilityConstraints(runId, doc, targetIndex, findings);

        return findings;
    }

    private boolean isProhibitedField(String fieldName) {
        if (fieldName == null) return false;
        String normalized = fieldName.trim().toLowerCase(Locale.ROOT);
        for (String term : PROHIBITED_FIELD_TERMS) {
            if (normalized.equals(term) || normalized.contains(term)) {
                return true;
            }
        }
        return false;
    }

    private void checkProhibitedFieldsInJson(
            String runId,
            SearchDocumentEnvelope doc,
            String targetIndex,
            JsonNode node,
            List<ValidationFinding> findings) {

        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String fieldName = entry.getKey();
                if (isProhibitedField(fieldName)) {
                    findings.add(createProhibitedFieldFinding(runId, doc, targetIndex, fieldName));
                }
                checkProhibitedFieldsInJson(runId, doc, targetIndex, entry.getValue(), findings);
            }
        } else if (node.isArray()) {
            for (JsonNode item : node) {
                checkProhibitedFieldsInJson(runId, doc, targetIndex, item, findings);
            }
        }
    }

    private ValidationFinding createProhibitedFieldFinding(
            String runId,
            SearchDocumentEnvelope doc,
            String targetIndex,
            String fieldName) {

        log.warn("Privacy violation detected in runId={} for entity {}:{} - prohibited field '{}' discovered",
                runId, doc.getEntityType(), doc.getSourceId(), fieldName);

        return ValidationFinding.builder()
                .findingId(UUID.randomUUID().toString())
                .runId(runId)
                .ruleId("RULE_PRIVACY_PROHIBITED_FIELD")
                .entityType(doc.getEntityType())
                .sourceId(doc.getSourceId())
                .indexName(targetIndex)
                .fieldName(fieldName)
                .severity(ValidationSeverity.CRITICAL)
                .category(ValidationCategory.PRIVACY)
                .expectedStatus("FIELD_EXCLUDED")
                .actualStatus("[PROHIBITED_FIELD_EXPOSED]")
                .details(String.format("Document contains prohibited sensitive field '%s'. Value is strictly suppressed from audit logs.", fieldName))
                .remediationRecommendation("Strip the prohibited field from document converters and sanitize OpenSearch mapping")
                .detectedAt(LocalDateTime.now())
                .build();
    }

    private void validateVisibilityConstraints(
            String runId,
            SearchDocumentEnvelope doc,
            String targetIndex,
            List<ValidationFinding> findings) {

        if (doc.getEntityType() == SearchEntityType.CANDIDATE) {
            Map<String, Object> attrs = doc.getAttributes();
            Object publicProfile = attrs.get("publicProfile");
            Object searchable = attrs.get("searchable");

            boolean isPrivate = (publicProfile != null && Boolean.FALSE.equals(publicProfile)) ||
                    (searchable != null && Boolean.FALSE.equals(searchable));

            if (isPrivate && doc.getVisibility() == SearchVisibility.PUBLIC) {
                findings.add(ValidationFinding.builder()
                        .findingId(UUID.randomUUID().toString())
                        .runId(runId)
                        .ruleId("RULE_PRIVACY_VISIBILITY_OVEREXPOSURE")
                        .entityType(doc.getEntityType())
                        .sourceId(doc.getSourceId())
                        .indexName(targetIndex)
                        .severity(ValidationSeverity.HIGH)
                        .category(ValidationCategory.PRIVACY)
                        .expectedStatus("RESTRICTED_OR_PRIVATE")
                        .actualStatus("PUBLIC")
                        .details("Candidate has disabled publicProfile/searchable but document visibility is PUBLIC")
                        .remediationRecommendation("Set SearchVisibility to PRIVATE or exclude from candidate index")
                        .detectedAt(LocalDateTime.now())
                        .build());
            }
        }
    }
}

