package com.hyrrapp.search.retrieval;

import com.hyrrapp.search.api.SearchExecutionUnavailableException;
import com.hyrrapp.search.document.SearchEntityRegistry;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.index.multitenant.IndexFamilyMetadata;
import com.hyrrapp.search.index.multitenant.IndexLifecycleState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Resolves a logical {@link SearchEntityType} to its canonical OpenSearch read alias
 * via {@link CanonicalIndexRegistry} while enforcing index lifecycle readability rules (Module 20).
 */
@Component
@RequiredArgsConstructor
public class SearchIndexAliasResolver {

    private final SearchEntityRegistry entityRegistry;
    private final CanonicalIndexRegistry indexRegistry;

    /**
     * Resolves the verified OpenSearch read alias (e.g., {@code hirrapp_jobs_read}) for the given entity type.
     *
     * @throws SearchExecutionUnavailableException if the entity type has no index family or if the index family
     *                                             is in an unreadable lifecycle state ({@code RETIRED} or {@code FAILED})
     */
    public String resolveReadAlias(SearchEntityType entityType) {
        if (entityType == null || !entityRegistry.isRegistered(entityType) || !entityRegistry.get(entityType).isActive()) {
            throw new SearchExecutionUnavailableException("Search entity type is not registered or active");
        }

        IndexFamily family = mapToIndexFamily(entityType);
        IndexFamilyMetadata metadata = indexRegistry.get(family);
        IndexLifecycleState state = metadata.getLifecycleState();

        // Reject RETIRED, FAILED, or PROVISIONING states; allow ACTIVE, DEGRADED, MIGRATING, READ_ONLY, RETIRING,
        // and PLANNED (initial in-memory registry default before explicit cluster provisioning transition).
        if (state == IndexLifecycleState.RETIRED || state == IndexLifecycleState.FAILED || state == IndexLifecycleState.PROVISIONING) {
            throw new SearchExecutionUnavailableException(
                    "Search index family for entity type '" + entityType.getCode() + "' is not available for read queries"
            );
        }

        String readAlias = metadata.getReadAlias();
        if (readAlias == null || readAlias.isBlank()) {
            throw new SearchExecutionUnavailableException(
                    "Canonical read alias is not configured for entity type '" + entityType.getCode() + "'"
            );
        }
        return readAlias;
    }

    public IndexFamily mapToIndexFamily(SearchEntityType entityType) {
        return switch (entityType) {
            case JOB -> IndexFamily.JOB;
            case CANDIDATE -> IndexFamily.CANDIDATE;
            case COMPANY -> IndexFamily.COMPANY;
            case DOCUMENT -> IndexFamily.DOCUMENT;
            case RECRUITMENT_CONTENT -> throw new SearchExecutionUnavailableException(
                    "Search retrieval execution is not yet available for entity type 'content' (no canonical index family provisioned)"
            );
        };
    }
}

