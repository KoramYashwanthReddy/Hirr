package com.hyrrapp.search.document;

import com.hyrrapp.search.model.CandidateSearchProjection;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class CandidateSearchDocumentMapper implements SearchDocumentMapper<CandidateSearchProjection> {

    @Override
    public SearchEntityType getSupportedEntityType() {
        return SearchEntityType.CANDIDATE;
    }

    @Override
    public SearchDocumentEnvelope toDocument(CandidateSearchProjection candidate) {
        Objects.requireNonNull(candidate, "CandidateSearchProjection must not be null");
        Objects.requireNonNull(candidate.getId(), "Candidate id must not be null");

        String docId = SearchDocumentId.of(SearchEntityType.CANDIDATE, candidate.getId()).getValue();

        List<String> skillList = parseSkills(candidate.getSkills());
        String skillsText = String.join(" ", skillList);

        StringBuilder contentBuilder = new StringBuilder();
        if (candidate.getFullName() != null) contentBuilder.append(candidate.getFullName()).append(" ");
        if (candidate.getHeadline() != null) contentBuilder.append(candidate.getHeadline()).append(" ");
        if (!skillsText.isEmpty()) contentBuilder.append(skillsText).append(" ");
        if (candidate.getCurrentCompany() != null) contentBuilder.append(candidate.getCurrentCompany()).append(" ");
        if (candidate.getLocation() != null) contentBuilder.append(candidate.getLocation());

        boolean isPublic = Boolean.TRUE.equals(candidate.getPublicProfile()) && Boolean.TRUE.equals(candidate.getSearchable());
        SearchVisibility visibility = isPublic ? SearchVisibility.PUBLIC : SearchVisibility.PRIVATE;

        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id(docId)
                .entityType(SearchEntityType.CANDIDATE)
                .sourceId(candidate.getId())
                .companyId(null) // Independent professional profile
                .schemaVersion(SearchDocumentEnvelope.CURRENT_SCHEMA_VERSION)
                .title(candidate.getFullName() != null && !candidate.getFullName().isBlank() ? candidate.getFullName().trim() : "Anonymous Candidate")
                .content(contentBuilder.toString().trim())
                .visibility(visibility)
                .sourceUpdatedAt(candidate.getUpdatedAt())
                .build();

        envelope.addAttribute("userId", candidate.getUserId());
        envelope.addAttribute("headline", candidate.getHeadline() != null ? candidate.getHeadline().trim() : "");
        envelope.addAttribute("location", candidate.getLocation() != null ? candidate.getLocation().trim() : "");
        envelope.addAttribute("skills", skillList);
        envelope.addAttribute("skillsText", skillsText);
        envelope.addAttribute("experienceYears", candidate.getExperienceYears() != null ? candidate.getExperienceYears() : 0);
        envelope.addAttribute("currentCompany", candidate.getCurrentCompany() != null ? candidate.getCurrentCompany().trim() : "");
        envelope.addAttribute("avatarUrl", candidate.getAvatarUrl() != null ? candidate.getAvatarUrl().trim() : "");
        envelope.addAttribute("publicProfile", Boolean.TRUE.equals(candidate.getPublicProfile()));
        envelope.addAttribute("searchable", Boolean.TRUE.equals(candidate.getSearchable()));

        envelope.validate();
        return envelope;
    }

    private List<String> parseSkills(String rawSkills) {
        if (rawSkills == null || rawSkills.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(rawSkills.split("[,;]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }
}
