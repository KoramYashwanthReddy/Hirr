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
 * Filter and query criteria for recruiter personalized candidate discovery (Module 17).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateDiscoveryFilterRequest {

    /**
     * Target job requisition ID. If null, general company talent discovery is performed.
     */
    private Long jobId;

    /**
     * Technical or professional skills to filter by.
     */
    private List<String> skills;

    /**
     * Minimum verified career experience in years.
     */
    private Double minExperience;

    /**
     * Maximum verified career experience in years.
     */
    private Double maxExperience;

    /**
     * Geographic location filter (city, country, or region substring).
     */
    private String location;

    /**
     * Work arrangement mode (e.g. REMOTE, HYBRID, ONSITE).
     */
    private String workMode;

    /**
     * Minimum compatibility score threshold (0.0 to 100.0).
     */
    private Double minScore;

    /**
     * Compatibility tier (EXCELLENT_MATCH, STRONG_MATCH, MODERATE_MATCH, DEVELOPING_FIT).
     */
    private String compatibilityLevel;

    /**
     * Whether candidate has already submitted an application for the target job.
     */
    private Boolean hasApplied;

    /**
     * Free text keyword search across candidate name, headline, and skills.
     */
    private String query;

    /**
     * Sorting criteria: COMPATIBILITY, EXPERIENCE, RECENT, NAME. Defaults to COMPATIBILITY.
     */
    @Builder.Default
    private String sortBy = "COMPATIBILITY";

    /**
     * Sort direction: ASC or DESC. Defaults to DESC.
     */
    @Builder.Default
    private String sortDirection = "DESC";

    /**
     * Generates a deterministic hash representing the active filter dimensions for cache keying.
     */
    public String toFilterHash() {
        StringBuilder sb = new StringBuilder();
        sb.append("j:").append(jobId != null ? jobId : "none").append(";");
        if (skills != null && !skills.isEmpty()) {
            String sortedSkills = skills.stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .map(String::toLowerCase)
                    .sorted()
                    .collect(Collectors.joining(","));
            sb.append("sk:").append(sortedSkills).append(";");
        }
        if (minExperience != null) sb.append("minE:").append(minExperience).append(";");
        if (maxExperience != null) sb.append("maxE:").append(maxExperience).append(";");
        if (location != null && !location.isBlank()) sb.append("loc:").append(location.trim().toLowerCase()).append(";");
        if (workMode != null && !workMode.isBlank()) sb.append("wm:").append(workMode.trim().toLowerCase()).append(";");
        if (minScore != null) sb.append("ms:").append(minScore).append(";");
        if (compatibilityLevel != null && !compatibilityLevel.isBlank()) sb.append("cl:").append(compatibilityLevel.trim().toUpperCase()).append(";");
        if (hasApplied != null) sb.append("ha:").append(hasApplied).append(";");
        if (query != null && !query.isBlank()) sb.append("q:").append(query.trim().toLowerCase()).append(";");
        sb.append("sb:").append(sortBy != null ? sortBy.trim().toUpperCase() : "COMPATIBILITY").append(";");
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
