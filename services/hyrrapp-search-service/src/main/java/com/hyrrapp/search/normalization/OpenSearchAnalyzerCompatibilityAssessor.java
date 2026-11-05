package com.hyrrapp.search.normalization;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.index.candidate.CandidateIndexDefinition;
import com.hyrrapp.search.index.company.CompanyIndexDefinition;
import com.hyrrapp.search.index.document.DocumentIndexDefinition;
import com.hyrrapp.search.index.job.JobIndexDefinition;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Assesses compatibility between {@link SearchQueryNormalizer} and the canonical OpenSearch index mappings
 * ({@code jobs-index-v1.json}, {@code candidates-index-v1.json}, {@code companies-index-v1.json},
 * {@code documents-index-v1.json}) without modifying or recreating existing indexes (Module 19 Section 9.1).
 */
@Component
@RequiredArgsConstructor
public class OpenSearchAnalyzerCompatibilityAssessor {

    private final JobIndexDefinition jobIndexDefinition;
    private final CandidateIndexDefinition candidateIndexDefinition;
    private final CompanyIndexDefinition companyIndexDefinition;
    private final DocumentIndexDefinition documentIndexDefinition;
    private final ObjectMapper objectMapper;

    public record AnalyzerCompatibilityReport(
            IndexFamily indexFamily,
            String physicalIndexName,
            List<String> configuredAnalyzers,
            List<String> configuredNormalizers,
            boolean lowercaseAligned,
            boolean asciiFoldingAligned,
            List<String> documentedMismatches
    ) {}

    /**
     * Inspects all four canonical HUSP index mapping schemas and reports analyzer compatibility
     * and known standard-tokenizer punctuation trade-offs for follow-up in Module 20.
     */
    public Map<IndexFamily, AnalyzerCompatibilityReport> assessAllIndexFamilies() {
        Map<IndexFamily, AnalyzerCompatibilityReport> reports = new LinkedHashMap<>();
        reports.put(IndexFamily.JOB, assessFamily(IndexFamily.JOB, jobIndexDefinition.getMappingJson()));
        reports.put(IndexFamily.CANDIDATE, assessFamily(IndexFamily.CANDIDATE, candidateIndexDefinition.getMappingJson()));
        reports.put(IndexFamily.COMPANY, assessFamily(IndexFamily.COMPANY, companyIndexDefinition.getMappingJson()));
        reports.put(IndexFamily.DOCUMENT, assessFamily(IndexFamily.DOCUMENT, documentIndexDefinition.getMappingJson()));
        return Collections.unmodifiableMap(reports);
    }

    private AnalyzerCompatibilityReport assessFamily(IndexFamily family, String mappingJson) {
        try {
            JsonNode root = objectMapper.readTree(mappingJson);
            JsonNode analysisNode = root.path("settings").path("index").path("analysis");

            List<String> analyzers = new ArrayList<>();
            analysisNode.path("analyzer").fieldNames().forEachRemaining(analyzers::add);

            List<String> normalizers = new ArrayList<>();
            analysisNode.path("normalizer").fieldNames().forEachRemaining(normalizers::add);

            boolean hasLowercase = mappingJson.contains("\"lowercase\"");
            boolean hasAsciiFolding = mappingJson.contains("\"asciifolding\"");

            List<String> mismatches = new ArrayList<>();
            if (mappingJson.contains("\"tokenizer\": \"standard\"") || mappingJson.contains("\"tokenizer\":\"standard\"")) {
                mismatches.add("STANDARD_TOKENIZER_SYMBOL_STRIPPING: OpenSearch 'standard' tokenizer on text fields strips '+', '#', and leading '.' (affecting 'C++', 'C#', '.NET' in full-text fields), whereas keyword fields with '*_keyword_normalizer' (e.g., attributes.skills, title.raw) preserve those symbols. Module 20 multi-field queries must target both keyword/raw subfields and text fields.");
            }
            if (mappingJson.contains("\"stop\"")) {
                mismatches.add("STOP_TOKEN_FILTER_ASYMMETRY: Full-text content analyzers ('*_text_analyzer') apply the 'stop' filter while title/name analyzers and SearchQueryNormalizer preserve English stopwords (e.g., 'IT', 'A+').");
            }

            return new AnalyzerCompatibilityReport(
                    family,
                    family.getPhysicalIndexName(),
                    Collections.unmodifiableList(analyzers),
                    Collections.unmodifiableList(normalizers),
                    hasLowercase,
                    hasAsciiFolding,
                    Collections.unmodifiableList(mismatches)
            );
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse canonical mapping JSON for family " + family, e);
        }
    }
}

