package com.hyrrapp.modules.search.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Encapsulates dynamic aggregate counts for discovery facet controls.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobSearchFilterSummaryDto implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    private long totalActiveJobs;

    @Builder.Default
    private Map<String, Long> workplaceCounts = new HashMap<>();

    @Builder.Default
    private Map<String, Long> experienceLevelCounts = new HashMap<>();

    @Builder.Default
    private Map<String, Long> employmentTypeCounts = new HashMap<>();

    @Builder.Default
    private List<FacetCountDto> topDepartments = new ArrayList<>();

    @Builder.Default
    private List<FacetCountDto> topLocations = new ArrayList<>();

    @Builder.Default
    private List<FacetCountDto> topSkills = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FacetCountDto implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        private String name;
        private long count;
    }
}
