package com.hyrrapp.search.document;

import lombok.Builder;
import lombok.Getter;

import java.util.Collections;
import java.util.Objects;
import java.util.Set;

/**
 * Metadata descriptor describing a registered searchable entity type in HUSP.
 */
@Getter
@Builder
public class SearchEntityMetadata {

    private final SearchEntityType entityType;
    private final String label;
    private final String authoritativeService;
    private final int schemaVersion;
    private final Set<String> searchableFields;
    private final Set<String> filterableFields;
    private final Set<String> sortableFields;
    private final Set<String> displayFields;
    private final boolean tenantScoped;
    private final boolean active;

    public SearchEntityMetadata(
            SearchEntityType entityType,
            String label,
            String authoritativeService,
            int schemaVersion,
            Set<String> searchableFields,
            Set<String> filterableFields,
            Set<String> sortableFields,
            Set<String> displayFields,
            boolean tenantScoped,
            boolean active
    ) {
        this.entityType = Objects.requireNonNull(entityType, "entityType must not be null");
        this.label = Objects.requireNonNull(label, "label must not be null");
        this.authoritativeService = Objects.requireNonNull(authoritativeService, "authoritativeService must not be null");
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("schemaVersion must be >= 1, got: " + schemaVersion);
        }
        this.schemaVersion = schemaVersion;
        this.searchableFields = searchableFields != null ? Set.copyOf(searchableFields) : Collections.emptySet();
        this.filterableFields = filterableFields != null ? Set.copyOf(filterableFields) : Collections.emptySet();
        this.sortableFields = sortableFields != null ? Set.copyOf(sortableFields) : Collections.emptySet();
        this.displayFields = displayFields != null ? Set.copyOf(displayFields) : Collections.emptySet();
        this.tenantScoped = tenantScoped;
        this.active = active;
    }
}

