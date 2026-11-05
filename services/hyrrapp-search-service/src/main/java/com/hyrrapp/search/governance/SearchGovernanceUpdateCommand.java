package com.hyrrapp.search.governance;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Validated command for updating administrative search governance policies (Module 41).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchGovernanceUpdateCommand {

    @Min(value = 1, message = "defaultPageSize must be at least 1")
    @Max(value = 100, message = "defaultPageSize must not exceed 100")
    private Integer defaultPageSize;

    @Min(value = 1, message = "maxPageSize must be at least 1")
    @Max(value = 100, message = "maxPageSize must not exceed 100")
    private Integer maxPageSize;

    private Boolean destructiveOperationsPermitted;

    private Map<String, Boolean> featureFlags;

    private String reason;
}

