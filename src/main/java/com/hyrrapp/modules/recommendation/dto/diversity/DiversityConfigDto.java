package com.hyrrapp.modules.recommendation.dto.diversity;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

/**
 * Tenant-level and global runtime configuration for Diversity, Freshness & Duplicate Suppression (Module 22).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DiversityConfigDto {

    /** Master switch for diversity and suppression engine */
    @Builder.Default
    private Boolean diversityEnabled = true;

    /** Maximum allowed recommendations from the same company in the top results */
    @Min(1)
    @Max(20)
    @Builder.Default
    private Integer maxPerCompany = 2;

    /** Maximum allowed recommendations from the same role category/domain */
    @Min(1)
    @Max(20)
    @Builder.Default
    private Integer maxPerCategory = 3;

    /** Window in days over which source freshness decay applies */
    @Min(1)
    @Max(365)
    @Builder.Default
    private Integer freshnessDecayDays = 30;

    /** Maximum score boost for ultra-fresh opportunities */
    @DecimalMin("0.0")
    @DecimalMax("50.0")
    @Builder.Default
    private Double freshnessMaxBoost = 15.0;

    /** Window in days to consider prior impressions as fatigue triggers */
    @Min(1)
    @Max(90)
    @Builder.Default
    private Integer impressionCooldownDays = 7;

    /** Score penalty applied to items repeatedly rendered without user engagement */
    @DecimalMin("0.0")
    @DecimalMax("50.0")
    @Builder.Default
    private Double impressionFatiguePenalty = 10.0;

    /** Similarity threshold (0.0 to 1.0) above which items in same cluster are near-duplicates */
    @DecimalMin("0.5")
    @DecimalMax("1.0")
    @Builder.Default
    private Double nearDuplicateThreshold = 0.85;
}
