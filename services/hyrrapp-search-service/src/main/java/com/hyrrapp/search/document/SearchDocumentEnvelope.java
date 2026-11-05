package com.hyrrapp.search.document;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Canonical Search Document Envelope for all searchable entities across HUSP.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SearchDocumentEnvelope implements Serializable {

    public static final int CURRENT_SCHEMA_VERSION = 1;

    /**
     * Deterministic document ID, e.g. "job:101", "candidate:502", "company:42".
     */
    private String id;

    /**
     * Canonical entity type category.
     */
    private SearchEntityType entityType;

    /**
     * Authoritative source primary key identifier.
     */
    private Long sourceId;

    /**
     * Owning company/tenant identifier, where applicable. Null for global/independent entities.
     */
    private Long companyId;

    /**
     * Document envelope schema version. Starting baseline is 1.
     */
    @Builder.Default
    private int schemaVersion = CURRENT_SCHEMA_VERSION;

    /**
     * Human-readable display title (e.g., Job Title, Candidate Full Name, Company Name).
     */
    private String title;

    /**
     * Aggregated searchable full-text content.
     */
    private String content;

    /**
     * Privacy and visibility classification.
     */
    @Builder.Default
    private SearchVisibility visibility = SearchVisibility.PUBLIC;

    /**
     * Timestamp when the authoritative source record was last modified.
     */
    private LocalDateTime sourceUpdatedAt;

    /**
     * Timestamp when this search document was derived / indexed.
     */
    @Builder.Default
    private LocalDateTime indexedAt = LocalDateTime.now();

    /**
     * Domain-specific structured, filterable, and sortable attributes.
     */
    @Builder.Default
    private Map<String, Object> attributes = new HashMap<>();

    public Map<String, Object> getAttributes() {
        if (attributes == null) {
            attributes = new HashMap<>();
        }
        return attributes;
    }

    public void addAttribute(String key, Object value) {
        if (key != null && !key.isBlank() && value != null) {
            getAttributes().put(key, value);
        }
    }

    /**
     * Validates the structural integrity and required invariants of the document.
     */
    public void validate() {
        Objects.requireNonNull(entityType, "SearchDocumentEnvelope.entityType must not be null");
        Objects.requireNonNull(sourceId, "SearchDocumentEnvelope.sourceId must not be null");
        if (sourceId <= 0) {
            throw new IllegalArgumentException("sourceId must be greater than zero, got: " + sourceId);
        }
        if (id == null || id.isBlank()) {
            this.id = SearchDocumentId.of(entityType, sourceId).getValue();
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("SearchDocumentEnvelope.title must not be null or blank");
        }
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("SearchDocumentEnvelope.schemaVersion must be >= 1, got: " + schemaVersion);
        }
        if (visibility == null) {
            this.visibility = SearchVisibility.PUBLIC;
        }
        if (indexedAt == null) {
            this.indexedAt = LocalDateTime.now();
        }
    }
}

