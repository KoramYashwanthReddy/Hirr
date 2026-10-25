package com.hyrrapp.search.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FacetResponse {
    private List<FacetBucket> workModes;
    private List<FacetBucket> employmentTypes;
    private List<FacetBucket> experienceLevels;
    private List<FacetBucket> locations;
    private List<FacetBucket> departments;
    private List<FacetBucket> companies;
    private List<FacetBucket> industries;
    private Map<String, Integer> salaryRange;
}
