package com.hyrrapp.search.retrieval;

import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchDocumentId;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import com.hyrrapp.search.dto.CandidateSearchResultDto;
import com.hyrrapp.search.dto.CompanySearchResultDto;
import com.hyrrapp.search.dto.DocumentSearchResultDto;
import com.hyrrapp.search.dto.JobSearchResultDto;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.client.opensearch.core.search.Hit;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Safely maps OpenSearch {@link Hit} payloads wrapping {@link SearchDocumentEnvelope} into
 * approved public/tenant search result DTOs without exposing raw index documents or sensitive fields (Module 20).
 */
@Slf4j
@Component
public class OpenSearchHitResultMapper {

    public List<JobSearchResultDto> mapJobHits(List<Hit<SearchDocumentEnvelope>> hits) {
        if (hits == null || hits.isEmpty()) {
            return List.of();
        }
        List<JobSearchResultDto> results = new ArrayList<>(hits.size());
        for (Hit<SearchDocumentEnvelope> hit : hits) {
            SearchDocumentEnvelope doc = hit.source();
            if (!isEligibleDocument(doc, SearchEntityType.JOB)) {
                continue;
            }
            Map<String, Object> attrs = safeAttributes(doc);
            results.add(JobSearchResultDto.builder()
                    .id(resolveCanonicalId(doc))
                    .title(doc.getTitle())
                    .companyName(asString(attrs.get("companyName")))
                    .companyId(doc.getCompanyId() != null ? doc.getCompanyId() : asLong(attrs.get("companyId")))
                    .location(asString(attrs.get("location")))
                    .workMode(asString(attrs.get("workMode")))
                    .employmentType(asString(attrs.get("employmentType")))
                    .experienceLevel(asString(attrs.get("experienceLevel")))
                    .department(asString(attrs.get("department")))
                    .skills(asStringList(attrs.get("skills")))
                    .salaryMin(asInteger(attrs.get("salaryMin")))
                    .salaryMax(asInteger(attrs.get("salaryMax")))
                    .currency(asString(attrs.get("currency")))
                    .status(asString(attrs.get("status")))
                    .postedAt(doc.getSourceUpdatedAt())
                    .easyApply(asBoolean(attrs.get("easyApply")))
                    .applicantCount(asInteger(attrs.get("applicantCount")))
                    .score(hit.score())
                    .build());
        }
        return Collections.unmodifiableList(results);
    }

    public List<CompanySearchResultDto> mapCompanyHits(List<Hit<SearchDocumentEnvelope>> hits) {
        if (hits == null || hits.isEmpty()) {
            return List.of();
        }
        List<CompanySearchResultDto> results = new ArrayList<>(hits.size());
        for (Hit<SearchDocumentEnvelope> hit : hits) {
            SearchDocumentEnvelope doc = hit.source();
            if (!isEligibleDocument(doc, SearchEntityType.COMPANY)) {
                continue;
            }
            Map<String, Object> attrs = safeAttributes(doc);
            results.add(CompanySearchResultDto.builder()
                    .id(resolveCanonicalId(doc))
                    .name(doc.getTitle())
                    .industry(asString(attrs.get("industry")))
                    .location(asString(attrs.get("location")))
                    .description(doc.getContent())
                    .website(asString(attrs.get("website")))
                    .sizeRange(asString(attrs.get("sizeRange")))
                    .logoUrl(asString(attrs.get("logoUrl")))
                    .activeJobsCount(asInteger(attrs.get("activeJobsCount")))
                    .verified(asBoolean(attrs.get("verified")))
                    .status(attrs.containsKey("status") ? asString(attrs.get("status")) : "ACTIVE")
                    .score(hit.score())
                    .build());
        }
        return Collections.unmodifiableList(results);
    }

    public List<CandidateSearchResultDto> mapCandidateHits(List<Hit<SearchDocumentEnvelope>> hits) {
        if (hits == null || hits.isEmpty()) {
            return List.of();
        }
        List<CandidateSearchResultDto> results = new ArrayList<>(hits.size());
        for (Hit<SearchDocumentEnvelope> hit : hits) {
            SearchDocumentEnvelope doc = hit.source();
            if (!isEligibleDocument(doc, SearchEntityType.CANDIDATE)) {
                continue;
            }
            Map<String, Object> attrs = safeAttributes(doc);
            // Secondary privacy guard: never map a candidate whose searchable or publicProfile flag is false
            if (Boolean.FALSE.equals(asBoolean(attrs.get("searchable")))
                    || Boolean.FALSE.equals(asBoolean(attrs.get("publicProfile")))) {
                continue;
            }
            results.add(CandidateSearchResultDto.builder()
                    .id(resolveCanonicalId(doc))
                    .userId(asLong(attrs.get("userId")))
                    .fullName(doc.getTitle())
                    .headline(asString(attrs.get("headline")))
                    .location(asString(attrs.get("location")))
                    .skills(asStringList(attrs.get("skills")))
                    .experienceYears(asInteger(attrs.get("experienceYears")))
                    .currentCompany(asString(attrs.get("currentCompany")))
                    .avatarUrl(asString(attrs.get("avatarUrl")))
                    .score(hit.score())
                    .build());
        }
        return Collections.unmodifiableList(results);
    }

    public List<DocumentSearchResultDto> mapDocumentHits(List<Hit<SearchDocumentEnvelope>> hits, Long requiredTenantId) {
        if (hits == null || hits.isEmpty()) {
            return List.of();
        }
        List<DocumentSearchResultDto> results = new ArrayList<>(hits.size());
        for (Hit<SearchDocumentEnvelope> hit : hits) {
            SearchDocumentEnvelope doc = hit.source();
            if (!isEligibleDocument(doc, SearchEntityType.DOCUMENT)) {
                continue;
            }
            // Secondary tenant isolation guard at mapping boundary
            if (requiredTenantId != null && !Objects.equals(requiredTenantId, doc.getCompanyId())) {
                log.warn("Filtered out cross-tenant document hit during result mapping");
                continue;
            }
            Map<String, Object> attrs = safeAttributes(doc);
            if (Boolean.FALSE.equals(asBoolean(attrs.get("isActive")))) {
                continue;
            }
            results.add(DocumentSearchResultDto.builder()
                    .id(resolveCanonicalId(doc))
                    .title(doc.getTitle())
                    .documentCategory(asString(attrs.get("documentCategory")))
                    .originalFilename(asString(attrs.get("originalFilename")))
                    .mimeType(asString(attrs.get("mimeType")))
                    .fileSize(asLong(attrs.get("fileSize")))
                    .verificationStatus(asString(attrs.get("verificationStatus")))
                    .companyId(doc.getCompanyId())
                    .candidateId(asLong(attrs.get("candidateId")))
                    .isActive(attrs.containsKey("isActive") ? asBoolean(attrs.get("isActive")) : true)
                    .updatedAt(doc.getSourceUpdatedAt())
                    .score(hit.score())
                    .build());
        }
        return Collections.unmodifiableList(results);
    }

    private boolean isEligibleDocument(SearchDocumentEnvelope doc, SearchEntityType expectedType) {
        if (doc == null) {
            return false;
        }
        if (doc.getVisibility() == SearchVisibility.DELETED) {
            return false;
        }
        if (doc.getEntityType() != null && doc.getEntityType() != expectedType) {
            return false;
        }
        return resolveCanonicalId(doc) != null;
    }

    private Long resolveCanonicalId(SearchDocumentEnvelope doc) {
        if (doc.getSourceId() != null) {
            return doc.getSourceId();
        }
        if (doc.getId() != null && doc.getId().contains(":")) {
            try {
                return SearchDocumentId.parse(doc.getId()).getSourceId();
            } catch (Exception ignored) {
                return null;
            }
        }
        return null;
    }

    private Map<String, Object> safeAttributes(SearchDocumentEnvelope doc) {
        return doc.getAttributes() != null ? doc.getAttributes() : Map.of();
    }

    private String asString(Object val) {
        return val != null ? String.valueOf(val) : null;
    }

    private Long asLong(Object val) {
        if (val instanceof Number n) {
            return n.longValue();
        }
        if (val instanceof String s && !s.isBlank()) {
            try {
                return Long.parseLong(s.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private Integer asInteger(Object val) {
        if (val instanceof Number n) {
            return n.intValue();
        }
        if (val instanceof String s && !s.isBlank()) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private Boolean asBoolean(Object val) {
        if (val instanceof Boolean b) {
            return b;
        }
        if (val instanceof String s && !s.isBlank()) {
            return Boolean.parseBoolean(s.trim());
        }
        return null;
    }

    private List<String> asStringList(Object val) {
        if (val instanceof Collection<?> col) {
            return col.stream()
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
        }
        if (val instanceof String s && !s.isBlank()) {
            String[] parts = s.split("[,;|]+");
            List<String> list = new ArrayList<>(parts.length);
            for (String p : parts) {
                String trimmed = p.trim();
                if (!trimmed.isEmpty()) {
                    list.add(trimmed);
                }
            }
            return Collections.unmodifiableList(list);
        }
        return List.of();
    }
}

