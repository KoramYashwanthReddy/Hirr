package com.hyrrapp.search.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.index.multitenant.IndexLifecycleState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.mapping.TypeMapping;
import org.opensearch.client.opensearch.indices.IndexSettings;
import org.opensearch.client.opensearch.indices.UpdateAliasesRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.io.StringReader;
import java.util.Map;

/**
 * Ensures canonical OpenSearch physical indices and read/write aliases exist
 * on startup before Kafka ingestion listeners begin consuming events.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "hyrrapp.search.opensearch", name = "enabled", havingValue = "true")
public class OpenSearchIndexAliasBootstrap implements SmartInitializingSingleton {

    private final ObjectProvider<OpenSearchClient> clientProvider;
    private final CanonicalIndexRegistry indexRegistry;
    private final ObjectMapper objectMapper;

    @Override
    public void afterSingletonsInstantiated() {
        OpenSearchClient client = clientProvider.getIfAvailable();
        if (client == null) {
            return;
        }
        ensureAllFamiliesProvisioned(client);
    }

    public void ensureAllFamiliesProvisioned(OpenSearchClient client) {
        for (IndexFamily family : IndexFamily.values()) {
            try {
                ensureFamily(client, family);
            } catch (Exception ex) {
                log.warn("Failed to provision OpenSearch index/aliases for family [{}]: {}",
                        family.name(), ex.getMessage());
            }
        }
    }

    private static final Map<IndexFamily, String> MAPPING_RESOURCES = Map.of(
            IndexFamily.JOB, "opensearch/mappings/jobs-index-v1.json",
            IndexFamily.CANDIDATE, "opensearch/mappings/candidates-index-v1.json",
            IndexFamily.COMPANY, "opensearch/mappings/companies-index-v1.json",
            IndexFamily.DOCUMENT, "opensearch/mappings/documents-index-v1.json"
    );

    private void ensureFamily(OpenSearchClient client, IndexFamily family) throws Exception {
        String physicalIndex = family.getPhysicalIndexName();
        String readAlias = family.getReadAlias();
        String writeAlias = family.getWriteAlias();

        boolean physicalExists = client.indices().exists(e -> e.index(physicalIndex)).value();
        if (!physicalExists) {
            String resourcePath = MAPPING_RESOURCES.get(family);
            ClassPathResource resource = resourcePath != null ? new ClassPathResource(resourcePath) : null;
            if (resource != null && resource.exists()) {
                var mapper = client._transport().jsonpMapper();
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    IndexSettings settings = root.has("settings")
                            ? IndexSettings._DESERIALIZER.deserialize(
                                    mapper.jsonProvider().createParser(new StringReader(objectMapper.writeValueAsString(root.get("settings")))),
                                    mapper)
                            : null;
                    TypeMapping mappings = root.has("mappings")
                            ? TypeMapping._DESERIALIZER.deserialize(
                                    mapper.jsonProvider().createParser(new StringReader(objectMapper.writeValueAsString(root.get("mappings")))),
                                    mapper)
                            : null;
                    client.indices().create(c -> {
                        c.index(physicalIndex);
                        if (settings != null) c.settings(settings);
                        if (mappings != null) c.mappings(mappings);
                        return c;
                    });
                }
                log.info("Created OpenSearch physical index [{}] using canonical mapping [{}]", physicalIndex, resourcePath);
            } else {
                client.indices().create(c -> c
                        .index(physicalIndex)
                        .settings(s -> s
                                .numberOfShards("1")
                                .numberOfReplicas("0")
                        )
                );
                log.info("Created OpenSearch physical index [{}] for family [{}]", physicalIndex, family.name());
            }
        }

        boolean readAliasExists = client.indices().existsAlias(a -> a.name(readAlias)).value();
        boolean writeAliasExists = client.indices().existsAlias(a -> a.name(writeAlias)).value();

        // Guard against an earlier auto-created physical index sharing the write alias name
        if (!writeAliasExists && client.indices().exists(e -> e.index(writeAlias)).value()) {
            log.warn("Physical index [{}] conflicts with write alias name; skipping write alias creation.", writeAlias);
        } else if (!writeAliasExists || !readAliasExists) {
            UpdateAliasesRequest.Builder req = new UpdateAliasesRequest.Builder();
            if (!readAliasExists) {
                req.actions(a -> a.add(add -> add.index(physicalIndex).alias(readAlias)));
            }
            if (!writeAliasExists) {
                req.actions(a -> a.add(add -> add.index(physicalIndex).alias(writeAlias).isWriteIndex(true)));
            }
            client.indices().updateAliases(req.build());
            log.info("Provisioned OpenSearch aliases [{}, {}] -> [{}]", readAlias, writeAlias, physicalIndex);
        }

        indexRegistry.updateActiveIndex(family, physicalIndex, family.getSchemaVersion(), "Provisioned in OpenSearch");
        if (indexRegistry.get(family).getLifecycleState() == IndexLifecycleState.PLANNED) {
            indexRegistry.updateLifecycleState(family, IndexLifecycleState.PROVISIONING, "Index and aliases provisioned");
            indexRegistry.updateLifecycleState(family, IndexLifecycleState.ACTIVE, "Ready for read/write");
        }
    }
}
