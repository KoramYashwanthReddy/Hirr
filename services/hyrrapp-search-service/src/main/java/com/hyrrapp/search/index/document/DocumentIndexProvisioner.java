package com.hyrrapp.search.index.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.index.ProvisioningResult;
import com.hyrrapp.search.index.ProvisioningStatus;
import jakarta.json.spi.JsonProvider;
import jakarta.json.stream.JsonParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.client.json.jackson.JacksonJsonpMapper;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.mapping.TypeMapping;
import org.opensearch.client.opensearch.indices.IndexSettings;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.io.StringReader;

/**
 * Idempotent, non-destructive provisioner for the HirrApp Recruitment Documents & Content index.
 * Handles cluster health verification, index creation, alias binding, and zero-dependency graceful degradation.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentIndexProvisioner {

    private final OpenSearchProperties properties;
    private final ObjectProvider<OpenSearchClient> openSearchClientProvider;
    private final DocumentIndexDefinition indexDefinition;
    private final DocumentIndexMappingValidator mappingValidator;
    private final ObjectMapper objectMapper;

    /**
     * Provisions the recruitment documents index and read/write aliases idempotently.
     */
    public ProvisioningResult provisionIndex() {
        if (!properties.isEnabled()) {
            log.info("OpenSearch is disabled by configuration (search.opensearch.enabled=false). Skipping document index provisioning.");
            return new ProvisioningResult(
                    ProvisioningStatus.SKIPPED_DISABLED,
                    indexDefinition.getIndexName(),
                    "OpenSearch disabled; document index provisioning skipped safely.",
                    true
            );
        }

        OpenSearchClient client = openSearchClientProvider.getIfAvailable();
        if (client == null) {
            String msg = "OpenSearch is enabled but OpenSearchClient bean is not available in application context.";
            log.error(msg);
            return new ProvisioningResult(ProvisioningStatus.ERROR, indexDefinition.getIndexName(), msg, false);
        }

        String indexName = indexDefinition.getIndexName();
        String readAlias = indexDefinition.getReadAlias();
        String writeAlias = indexDefinition.getWriteAlias();

        try {
            // Validate mapping JSON upfront
            String mappingJson = indexDefinition.getMappingJson();
            mappingValidator.validateMappingJson(mappingJson);

            // Non-destructive check: Check if index already exists
            boolean exists = client.indices().exists(e -> e.index(indexName)).value();
            if (exists) {
                log.info("OpenSearch document index [{}] already exists. Preserving existing index and aliases non-destructively.", indexName);
                return new ProvisioningResult(
                        ProvisioningStatus.ALREADY_EXISTS,
                        indexName,
                        "Index already exists. Preserved without modification.",
                        true
                );
            }

            log.info("OpenSearch document index [{}] does not exist. Creating with aliases [{}, {}]...",
                    indexName, readAlias, writeAlias);

            JsonNode rootNode = objectMapper.readTree(mappingJson);
            JsonNode settingsNode = rootNode.get("settings");
            JsonNode mappingsNode = rootNode.get("mappings");

            JacksonJsonpMapper jsonpMapper = new JacksonJsonpMapper(objectMapper);

            // Deserialize IndexSettings
            String settingsJson = objectMapper.writeValueAsString(settingsNode);
            JsonParser settingsParser = JsonProvider.provider().createParser(new StringReader(settingsJson));
            IndexSettings settings = IndexSettings._DESERIALIZER.deserialize(settingsParser, jsonpMapper);

            // Deserialize TypeMapping
            String mappingsJson = objectMapper.writeValueAsString(mappingsNode);
            JsonParser mappingsParser = JsonProvider.provider().createParser(new StringReader(mappingsJson));
            TypeMapping typeMapping = TypeMapping._DESERIALIZER.deserialize(mappingsParser, jsonpMapper);

            // Create index with settings, mappings, and both read/write aliases
            client.indices().create(c -> c
                    .index(indexName)
                    .settings(settings)
                    .mappings(typeMapping)
                    .aliases(readAlias, a -> a.isWriteIndex(false))
                    .aliases(writeAlias, a -> a.isWriteIndex(true))
            );

            log.info("Successfully provisioned OpenSearch document index [{}] with aliases [{}, {}].",
                    indexName, readAlias, writeAlias);

            return new ProvisioningResult(
                    ProvisioningStatus.CREATED,
                    indexName,
                    "Successfully created index and configured read/write aliases.",
                    true
            );

        } catch (Exception e) {
            String errorMsg = String.format("Failed to provision document index [%s]: %s", indexName, e.getMessage());
            log.error(errorMsg, e);
            return new ProvisioningResult(ProvisioningStatus.ERROR, indexName, errorMsg, false);
        }
    }
}

