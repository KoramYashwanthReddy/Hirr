package com.hyrrapp.search.ranking.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrossDomainConfigDto {

    @Min(value = 1, message = "maxConsecutivePerDomain must be >= 1")
    @Max(value = 10, message = "maxConsecutivePerDomain must be <= 10")
    private Integer maxConsecutivePerDomain;

    @Min(value = 1, message = "maxConsecutivePerOrganization must be >= 1")
    @Max(value = 5, message = "maxConsecutivePerOrganization must be <= 5")
    private Integer maxConsecutivePerOrganization;

    @Min(value = 2, message = "maxLookaheadWindow must be >= 2")
    @Max(value = 20, message = "maxLookaheadWindow must be <= 20")
    private Integer maxLookaheadWindow;
}

