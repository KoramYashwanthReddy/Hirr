package com.hyrrapp.search.index.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchDocumentId;
import com.hyrrapp.search.document.SearchEntityType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Validator for Recruitment Document OpenSearch schema definitions and document envelopes.
 * Enforces dynamic: strict constraints, required fields, and corporate privacy / sensitive data minimization.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentIndexMappingValidator {

    private final ObjectMapper objectMapper;

    private static final Set<String> REQUIRED_PROPERTIES = Set.of(
            "id", "entityType", "sourceId", "schemaVersion",
            "title", "content", "visibility",
            "tenantId", "companyId", "attributes"
    );

    private static final Set<String> REQUIRED_ATTRIBUTES = Set.of(
            "documentCategory", "originalFilename", "mimeType",
            "fileSize", "fileChecksum", "verificationStatus",
            "candidateId", "applicationId", "ownerId", "isActive", "isPublic"
    );

    private static final List<String> PROHIBITED_FIELDS = List.of(
            "password", "hash", "secret", "token", "jwt",
            "storagereference", "storagecredentials", "verificationnotes",
            "privatenotes", "phone", "phonenumber", "email", "personalemail",
            "taxid", "gstin", "cin", "pan", "ssn", "ein",
            "bankaccount", "salaryoffer", "screeninganswers"
    );

    /**
     * Validates the document index mapping JSON structure.
     */
    public void validateMappingJson(String mappingJson) {
        if (mappingJson == null || mappingJson.isBlank()) {
            throw new IllegalArgumentException("Document mapping JSON must not be blank");
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(mappingJson);
        } catch (IOException e) {
            throw new IllegalArgumentException("Document mapping is not valid JSON", e);
        }

        if (!root.hasNonNull("settings")) {
            throw new IllegalStateException("Document mapping is missing 'settings' block");
        }

        JsonNode mappings = root.get("mappings");
        if (mappings == null || !mappings.isObject()) {
            throw new IllegalStateException("Document mapping is missing 'mappings' object");
        }

        JsonNode dynamicNode = mappings.get("dynamic");
        if (dynamicNode == null || !"strict".equalsIgnoreCase(dynamicNode.asText())) {
            throw new IllegalStateException("Root dynamic mapping must be 'strict', got: " + dynamicNode);
        }

        JsonNode properties = mappings.get("properties");
        if (properties == null || !properties.isObject()) {
            throw new IllegalStateException("Document mapping is missing 'properties' object");
        }

        for (String reqProp : REQUIRED_PROPERTIES) {
            if (!properties.has(reqProp)) {
                throw new IllegalStateException("Document mapping is missing required property: " + reqProp);
            }
        }

        JsonNode attributes = properties.get("attributes");
        if (attributes == null || !attributes.isObject()) {
            throw new IllegalStateException("Document mapping is missing 'attributes' object definition");
        }

        JsonNode attrDynamic = attributes.get("dynamic");
        if (attrDynamic == null || !"strict".equalsIgnoreCase(attrDynamic.asText())) {
            throw new IllegalStateException("Attributes dynamic mapping must be 'strict', got: " + attrDynamic);
        }

        JsonNode attrProperties = attributes.get("properties");
        if (attrProperties == null || !attrProperties.isObject()) {
            throw new IllegalStateException("Attributes block is missing 'properties'");
        }

        for (String reqAttr : REQUIRED_ATTRIBUTES) {
            if (!attrProperties.has(reqAttr)) {
                throw new IllegalStateException("Document mapping attributes missing required property: " + reqAttr);
            }
        }

        // Validate that no prohibited sensitive fields exist in mapping properties (case-insensitive)
        Set<String> propNames = new HashSet<>();
        properties.fieldNames().forEachRemaining(n -> propNames.add(n.toLowerCase()));

        Set<String> attrNames = new HashSet<>();
        attrProperties.fieldNames().forEachRemaining(n -> attrNames.add(n.toLowerCase()));

        for (String prohibited : PROHIBITED_FIELDS) {
            if (propNames.contains(prohibited) || attrNames.contains(prohibited)) {
                throw new IllegalStateException("Prohibited sensitive field detected in document mapping: " + prohibited);
            }
        }

        log.info("Document index mapping JSON validated successfully. Strict dynamic mapping and data minimization confirmed.");
    }

    /**
     * Validates a recruitment document search document envelope prior to indexing.
     */
    public void validateDocument(SearchDocumentEnvelope envelope) {
        if (envelope == null) {
            throw new IllegalArgumentException("SearchDocumentEnvelope must not be null");
        }

        if (envelope.getEntityType() != SearchEntityType.DOCUMENT && envelope.getEntityType() != SearchEntityType.RECRUITMENT_CONTENT) {
            throw new IllegalArgumentException("Invalid entityType for document search: " + envelope.getEntityType());
        }

        if (envelope.getSourceId() == null) {
            throw new IllegalArgumentException("Document sourceId must not be null");
        }

        SearchDocumentId expectedId = SearchDocumentId.of(envelope.getEntityType(), envelope.getSourceId());
        if (!expectedId.getValue().equals(envelope.getId())) {
            throw new IllegalArgumentException(String.format(
                    "Deterministic ID mismatch. Expected [%s], got [%s]", expectedId.getValue(), envelope.getId()
            ));
        }

        if (envelope.getSchemaVersion() != DocumentIndexDefinition.SCHEMA_VERSION) {
            throw new IllegalArgumentException(String.format(
                    "Schema version mismatch. Expected [%d], got [%d]", DocumentIndexDefinition.SCHEMA_VERSION, envelope.getSchemaVersion()
            ));
        }

        if (envelope.getTitle() == null || envelope.getTitle().isBlank()) {
            throw new IllegalArgumentException("Document title must not be blank");
        }

        if (envelope.getVisibility() == null) {
            throw new IllegalArgumentException("Document visibility must not be null");
        }

        // Verify data minimization / sensitive field exclusion
        for (String key : envelope.getAttributes().keySet()) {
            String lowerKey = key.toLowerCase();
            for (String prohibited : PROHIBITED_FIELDS) {
                if (lowerKey.contains(prohibited)) {
                    throw new SecurityException("Security violation: sensitive field '" + key + "' found in document search attributes");
                }
            }
        }
    }
}
