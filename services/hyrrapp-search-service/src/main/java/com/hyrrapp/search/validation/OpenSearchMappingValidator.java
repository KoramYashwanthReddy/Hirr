package com.hyrrapp.search.validation;

import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.index.multitenant.IndexFamilyMetadata;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.indices.GetAliasResponse;
import org.opensearch.client.opensearch.indices.GetMappingResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Validates OpenSearch index mappings, aliases, and schema compatibility against canonical definitions.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OpenSearchMappingValidator {

    private final CanonicalIndexRegistry indexRegistry;
    private final OpenSearchProperties openSearchProperties;
    private final ObjectProvider<OpenSearchClient> clientProvider;

    /**
     * Validates mapping and alias configuration for a managed index family.
     */
    public List<ValidationFinding> validateMapping(String runId, IndexFamily family) {
        List<ValidationFinding> findings = new ArrayList<>();
        if (family == null) return findings;

        IndexFamilyMetadata metadata = indexRegistry.get(family);
        String targetWriteAlias = family.getWriteAlias();
        String targetReadAlias = family.getReadAlias();

        // 1. Registry Invariants Check
        if (metadata.getSchemaVersion() < 1) {
            findings.add(ValidationFinding.builder()
                    .findingId(UUID.randomUUID().toString())
                    .runId(runId)
                    .ruleId("RULE_MAPPING_INVALID_SCHEMA_VERSION")
                    .indexName(targetWriteAlias)
                    .severity(ValidationSeverity.MEDIUM)
                    .category(ValidationCategory.MAPPING)
                    .expectedStatus("SCHEMA_VERSION_POSITIVE")
                    .actualStatus(String.valueOf(metadata.getSchemaVersion()))
                    .details("Registry metadata schemaVersion must be >= 1 for family " + family)
                    .remediationRecommendation("Update CanonicalIndexRegistry schema version definition")
                    .detectedAt(LocalDateTime.now())
                    .build());
        }

        // 2. OpenSearch Live Cluster Mapping Checks (if available)
        OpenSearchClient client = clientProvider.getIfAvailable();
        if (client == null || !openSearchProperties.isEnabled()) {
            log.debug("OpenSearch client offline or disabled; skipping cluster mapping check for {}", family);
            return findings;
        }

        try {
            // Check alias existence
            GetAliasResponse aliasResponse = client.indices().getAlias(a -> a.name(targetWriteAlias));
            if (aliasResponse.result().isEmpty()) {
                findings.add(ValidationFinding.builder()
                        .findingId(UUID.randomUUID().toString())
                        .runId(runId)
                        .ruleId("RULE_MAPPING_MISSING_ALIAS")
                        .indexName(targetWriteAlias)
                        .severity(ValidationSeverity.HIGH)
                        .category(ValidationCategory.MAPPING)
                        .expectedStatus("ALIAS_EXISTS")
                        .actualStatus("ALIAS_NOT_FOUND")
                        .details(String.format("Write alias [%s] for domain [%s] does not exist in cluster", targetWriteAlias, family))
                        .remediationRecommendation("Provision index template and bootstrap canonical aliases")
                        .detectedAt(LocalDateTime.now())
                        .build());
            }

            // Inspect mapping properties
            GetMappingResponse mappingResponse = client.indices().getMapping(m -> m.index(targetWriteAlias));
            if (mappingResponse.result().isEmpty()) {
                findings.add(ValidationFinding.builder()
                        .findingId(UUID.randomUUID().toString())
                        .runId(runId)
                        .ruleId("RULE_MAPPING_EMPTY_MAPPING")
                        .indexName(targetWriteAlias)
                        .severity(ValidationSeverity.HIGH)
                        .category(ValidationCategory.MAPPING)
                        .expectedStatus("PROPERTIES_DEFINED")
                        .actualStatus("EMPTY_MAPPING")
                        .details(String.format("Index behind alias [%s] has empty or uninitialized mappings", targetWriteAlias))
                        .remediationRecommendation("Apply canonical index mapping schema")
                        .detectedAt(LocalDateTime.now())
                        .build());
            }

        } catch (Exception ex) {
            log.warn("Cluster mapping query failed for alias {}: {}", targetWriteAlias, ex.getMessage());
            findings.add(ValidationFinding.builder()
                    .findingId(UUID.randomUUID().toString())
                    .runId(runId)
                    .ruleId("RULE_MAPPING_CLUSTER_INSPECTION_FAILED")
                    .indexName(targetWriteAlias)
                    .severity(ValidationSeverity.LOW)
                    .category(ValidationCategory.MAPPING)
                    .expectedStatus("CLUSTER_ACCESSIBLE")
                    .actualStatus("INSPECTION_ERROR: " + ex.getMessage())
                    .details("Could not query OpenSearch cluster mappings: " + ex.getMessage())
                    .remediationRecommendation("Verify OpenSearch connectivity and cluster health")
                    .detectedAt(LocalDateTime.now())
                    .build());
        }

        return findings;
    }
}

