package com.hyrrapp.search.index.candidate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.index.ProvisioningResult;
import com.hyrrapp.search.index.ProvisioningStatus;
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
 * Enterprise provisioner for the OpenSearch candidate index.
 * Enforces non-destructive initialization, alias routing, and zero-dependency fallback.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CandidateIndexProvisioner {

    private final OpenSearchProperties properties;
    private final ObjectProvider<OpenSearchClient> clientProvider;
    private final CandidateIndexDefinition indexDefinition;
    private final CandidateIndexMappingValidator validator;
    private final ObjectMapper objectMapper;

    /**
     * Idempotently provisions the candidate index if OpenSearch is enabled and the index does not yet exist.
     * Never drops, recreates, or overwrites existing indices.
     */
    public ProvisioningResult provisionIndex() {
        if (!properties.isEnabled()) {
            log.info("OpenSearch cluster is disabled (zero-dependency mode). Skipping candidate index provisioning.");
            return ProvisioningResult.skippedDisabled(indexDefinition.getIndexName());
        }

        OpenSearchClient client = clientProvider.getIfAvailable();
        if (client == null) {
            String msg = "OpenSearch is enabled but OpenSearchClient bean is not available";
            log.error(msg);
            return ProvisioningResult.error(indexDefinition.getIndexName(), msg);
        }

        try {
            String mappingJson = indexDefinition.getMappingJson();
            validator.validateMappingJson(mappingJson);

            boolean exists = client.indices().exists(e -> e.index(indexDefinition.getIndexName())).value();
            if (exists) {
                log.info("OpenSearch candidate index [{}] already exists. Non-destructive check passed.", indexDefinition.getIndexName());
                return ProvisioningResult.alreadyExists(indexDefinition.getIndexName());
            }

            log.info("Creating OpenSearch candidate index [{}] with schema version {}...",
                    indexDefinition.getIndexName(), indexDefinition.getSchemaVersion());

            JsonNode rootNode = objectMapper.readTree(mappingJson);
            JsonNode settingsNode = rootNode.get("settings");
            JsonNode mappingsNode = rootNode.get("mappings");

            JacksonJsonpMapper jsonpMapper = new JacksonJsonpMapper(objectMapper);

            IndexSettings settings = null;
            if (settingsNode != null && !settingsNode.isNull()) {
                try (JsonParser p = jsonpMapper.jsonProvider().createParser(new StringReader(settingsNode.toString()))) {
                    settings = IndexSettings._DESERIALIZER.deserialize(p, jsonpMapper);
                }
            }

            TypeMapping mappings = null;
            if (mappingsNode != null && !mappingsNode.isNull()) {
                try (JsonParser p = jsonpMapper.jsonProvider().createParser(new StringReader(mappingsNode.toString()))) {
                    mappings = TypeMapping._DESERIALIZER.deserialize(p, jsonpMapper);
                }
            }

            final IndexSettings finalSettings = settings;
            final TypeMapping finalMappings = mappings;

            client.indices().create(c -> {
                c.index(indexDefinition.getIndexName());
                if (finalSettings != null) {
                    c.settings(finalSettings);
                }
                if (finalMappings != null) {
                    c.mappings(finalMappings);
                }
                c.aliases(indexDefinition.getReadAlias(), a -> a);
                c.aliases(indexDefinition.getWriteAlias(), a -> a);
                return c;
            });

            log.info("Candidate index [{}] provisioned successfully with aliases: [{}, {}]",
                    indexDefinition.getIndexName(), indexDefinition.getReadAlias(), indexDefinition.getWriteAlias());
            return ProvisioningResult.created(indexDefinition.getIndexName());

        } catch (Exception e) {
            String msg = "Failed to provision candidate index [" + indexDefinition.getIndexName() + "]: " + e.getMessage();
            log.error(msg, e);
            return ProvisioningResult.error(indexDefinition.getIndexName(), msg);
        }
    }
}
