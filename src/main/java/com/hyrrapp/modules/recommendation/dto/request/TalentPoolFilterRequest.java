package com.hyrrapp.modules.recommendation.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Filter criteria for discovering candidates within a specific or dynamic talent pool (Module 18).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TalentPoolFilterRequest {

    /**
     * Target talent pool identifier (e.g. "java-backend", "cloud-devops", "frontend-modern").
     */
    private String poolId;

    /**
     * Optional target job requisition ID for job-anchored talent pools.
     */
    private Long jobId;

    /**
     * Optional reference candidate ID for similarity-anchored talent pools.
     */
    private Long referenceCandidateId;

    /**
     * Required or preferred skills to filter by.
     */
    private List<String> skills;

    /**
     * Professional role or specialization (e.g. "Backend Engineer", "DevOps").
     */
    private String specialization;

    /**
     * Seniority level (e.g. "ENTRY", "MID", "SENIOR", "LEAD").
     */
    private String seniority;

    /**
     * Minimum career tenure in years.
     */
    private Double minExperience;

    /**
     * Maximum career tenure in years.
     */
    private Double maxExperience;

    /**
     * Geographic location filter.
     */
    private String location;

    /**
     * Work arrangement mode (REMOTE, HYBRID, ONSITE).
     */
    private String workMode;

    /**
     * Minimum relevance threshold (0.0 to 100.0).
     */
    private Double minScore;

    /**
     * Application filter (true = applied, false = unapplied talent, null = all).
     */
    private Boolean hasApplied;

    /**
     * Free text keyword query.
     */
    private String query;

    /**
     * Sort criterion: RELEVANCE, EXPERIENCE, RECENT, NAME.
     */
    @Builder.Default
    private String sortBy = "RELEVANCE";

    /**
     * Sort direction: ASC or DESC.
     */
    @Builder.Default
    private String sortDirection = "DESC";

    /**
     * Deterministic hash for Redis cache keying.
     */
    public String toFilterHash() {
        StringBuilder sb = new StringBuilder();
        sb.append("p:").append(poolId != null ? poolId.trim().toLowerCase() : "all").append(";");
        sb.append("j:").append(jobId != null ? jobId : "none").append(";");
        sb.append("ref:").append(referenceCandidateId != null ? referenceCandidateId : "none").append(";");
        if (skills != null && !skills.isEmpty()) {
            String sortedSkills = skills.stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .map(String::toLowerCase)
                    .sorted()
                    .collect(Collectors.joining(","));
            sb.append("sk:").append(sortedSkills).append(";");
        }
        if (specialization != null && !specialization.isBlank()) sb.append("spec:").append(specialization.trim().toLowerCase()).append(";");
        if (seniority != null && !seniority.isBlank()) sb.append("sen:").append(seniority.trim().toUpperCase()).append(";");
        if (minExperience != null) sb.append("minE:").append(minExperience).append(";");
        if (maxExperience != null) sb.append("maxE:").append(maxExperience).append(";");
        if (location != null && !location.isBlank()) sb.append("loc:").append(location.trim().toLowerCase()).append(";");
        if (workMode != null && !workMode.isBlank()) sb.append("wm:").append(workMode.trim().toLowerCase()).append(";");
        if (minScore != null) sb.append("ms:").append(minScore).append(";");
        if (hasApplied != null) sb.append("ha:").append(hasApplied).append(";");
        if (query != null && !query.isBlank()) sb.append("q:").append(query.trim().toLowerCase()).append(";");
        sb.append("sb:").append(sortBy != null ? sortBy.trim().toUpperCase() : "RELEVANCE").append(";");
        sb.append("sd:").append(sortDirection != null ? sortDirection.trim().toUpperCase() : "DESC");

        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            return String.valueOf(sb.toString().hashCode());
        }
    }
}
