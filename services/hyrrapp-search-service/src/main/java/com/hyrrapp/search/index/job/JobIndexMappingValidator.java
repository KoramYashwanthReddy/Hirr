package com.hyrrapp.search.index.job;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchDocumentId;
import com.hyrrapp.search.document.SearchEntityType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * Validator for Job OpenSearch schema definitions and job document envelopes.
 * Enforces dynamic: strict constraints, required fields, and data minimization invariants.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JobIndexMappingValidator {

    private final ObjectMapper objectMapper;

    private static final Set<String> REQUIRED_PROPERTIES = Set.of(
            "id", "entityType", "sourceId", "schemaVersion",
            "title", "content", "visibility",
            "tenantId", "companyId", "attributes"
    );

    private static final Set<String> REQUIRED_ATTRIBUTES = Set.of(
            "companyName", "workMode", "employmentType", "experienceLevel",
            "department", "location", "skills", "skillsText",
            "salaryMin", "salaryMax", "currency", "easyApply",
            "status", "applicantCount"
    );

    private static final List<String> PROHIBITED_FIELDS = List.of(
            "password", "hash", "secret", "token", "jwt",
            "phone", "phonenumber", "email", "personalemail",
            "ssn", "dob", "dateofbirth",
            "approvalnotes", "approvedby", "closereason",
            "interviewernotes", "screeninganswers"
    );

    /**
     * Validates the job index mapping JSON structure.
     */
    public void validateMappingJson(String mappingJson) {
        if (mappingJson == null || mappingJson.isBlank()) {
            throw new IllegalArgumentException("Job mapping JSON must not be blank");
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(mappingJson);
        } catch (IOException e) {
            throw new IllegalArgumentException("Job mapping is not valid JSON", e);
        }

        if (!root.hasNonNull("settings")) {
            throw new IllegalStateException("Job mapping is missing 'settings' block");
        }

        JsonNode mappings = root.get("mappings");
        if (mappings == null || !mappings.isObject()) {
            throw new IllegalStateException("Job mapping is missing 'mappings' object");
        }

        JsonNode dynamicNode = mappings.get("dynamic");
        if (dynamicNode == null || !"strict".equalsIgnoreCase(dynamicNode.asText())) {
            throw new IllegalStateException("Root dynamic mapping must be 'strict' to prevent uncontrolled index pollution");
        }

        JsonNode properties = mappings.get("properties");
        if (properties == null || !properties.isObject()) {
            throw new IllegalStateException("Mappings must contain 'properties' object");
        }

        for (String prop : REQUIRED_PROPERTIES) {
            if (!properties.has(prop)) {
                throw new IllegalStateException("Job mapping missing required property: " + prop);
            }
        }

        JsonNode attributes = properties.get("attributes");
        if (attributes == null || !attributes.isObject()) {
            throw new IllegalStateException("Attributes must be an object type");
        }

        JsonNode attrDynamic = attributes.get("dynamic");
        if (attrDynamic == null || !"strict".equalsIgnoreCase(attrDynamic.asText())) {
            throw new IllegalStateException("Attributes dynamic mapping must be 'strict' to prevent leakage");
        }

        JsonNode attrProperties = attributes.get("properties");
        if (attrProperties == null || !attrProperties.isObject()) {
            throw new IllegalStateException("Attributes must define a 'properties' object");
        }

        for (String attr : REQUIRED_ATTRIBUTES) {
            if (!attrProperties.has(attr)) {
                throw new IllegalStateException("Job attributes mapping missing required attribute: " + attr);
            }
        }

        // Verify no prohibited sensitive fields appear in mapping definition
        java.util.Set<String> propNames = new java.util.HashSet<>();
        properties.fieldNames().forEachRemaining(n -> propNames.add(n.toLowerCase()));

        java.util.Set<String> attrNames = new java.util.HashSet<>();
        attrProperties.fieldNames().forEachRemaining(n -> attrNames.add(n.toLowerCase()));

        for (String prohibited : PROHIBITED_FIELDS) {
            if (propNames.contains(prohibited) || attrNames.contains(prohibited)) {
                throw new IllegalStateException("Prohibited sensitive field detected in job mapping: " + prohibited);
            }
        }
    }

    /**
     * Validates a job search document envelope prior to indexing.
     */
    public void validateDocument(SearchDocumentEnvelope envelope) {
        if (envelope == null) {
            throw new IllegalArgumentException("SearchDocumentEnvelope must not be null");
        }

        if (envelope.getEntityType() != SearchEntityType.JOB) {
            throw new IllegalArgumentException("Invalid entityType for job document: " + envelope.getEntityType());
        }

        if (envelope.getSourceId() == null) {
            throw new IllegalArgumentException("Job sourceId must not be null");
        }

        SearchDocumentId expectedId = SearchDocumentId.of(SearchEntityType.JOB, envelope.getSourceId());
        if (!expectedId.getValue().equals(envelope.getId())) {
            throw new IllegalArgumentException(String.format(
                    "Deterministic ID mismatch. Expected [%s], got [%s]", expectedId.getValue(), envelope.getId()
            ));
        }

        if (envelope.getSchemaVersion() != JobIndexDefinition.SCHEMA_VERSION) {
            throw new IllegalArgumentException(String.format(
                    "Schema version mismatch. Expected [%d], got [%d]", JobIndexDefinition.SCHEMA_VERSION, envelope.getSchemaVersion()
            ));
        }

        if (envelope.getTitle() == null || envelope.getTitle().isBlank()) {
            throw new IllegalArgumentException("Job title must not be blank");
        }

        if (envelope.getVisibility() == null) {
            throw new IllegalArgumentException("Job visibility must not be null");
        }

        // Verify data minimization / sensitive field exclusion
        for (String key : envelope.getAttributes().keySet()) {
            String lowerKey = key.toLowerCase();
            for (String prohibited : PROHIBITED_FIELDS) {
                if (lowerKey.contains(prohibited)) {
                    throw new SecurityException("Security violation: sensitive field '" + key + "' found in job search document attributes");
                }
            }
        }
    }
}
