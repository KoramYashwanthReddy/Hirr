package com.hyrrapp.search.index.document;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

/**
 * Canonical index definition for HirrApp Recruitment Documents & Content Metadata.
 * Encapsulates the index name, aliases, schema version, and mapping/settings resource.
 */
@Slf4j
@Component
public class DocumentIndexDefinition {

    public static final String INDEX_NAME = "hirrapp_documents_v1";
    public static final String READ_ALIAS = "hirrapp_documents_read";
    public static final String WRITE_ALIAS = "hirrapp_documents_write";
    public static final String MAPPING_RESOURCE = "opensearch/mappings/documents-index-v1.json";
    public static final int SCHEMA_VERSION = 1;

    private String cachedMappingJson;

    public String getIndexName() {
        return INDEX_NAME;
    }

    public String getReadAlias() {
        return READ_ALIAS;
    }

    public String getWriteAlias() {
        return WRITE_ALIAS;
    }

    public int getSchemaVersion() {
        return SCHEMA_VERSION;
    }

    public synchronized String getMappingJson() {
        if (cachedMappingJson != null) {
            return cachedMappingJson;
        }

        try (InputStream is = getClass().getClassLoader().getResourceAsStream(MAPPING_RESOURCE)) {
            if (is == null) {
                throw new IllegalStateException("OpenSearch document mapping resource not found on classpath: " + MAPPING_RESOURCE);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                cachedMappingJson = reader.lines().collect(Collectors.joining("\n"));
                return cachedMappingJson;
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read document index mapping JSON from: " + MAPPING_RESOURCE, e);
        }
    }
}

