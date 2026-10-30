package com.hyrrapp.modules.recruitment.talentpool.dto;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateRediscoveryQueryRequest {

    private String keywords;
    private List<String> skills;
    private String location;
    private String workMode;
    private Integer minYearsExperience;
    private Integer maxYearsExperience;
    private String pastApplicationStatus;
    private String tag;
    private Long excludePoolId;
    @Builder.Default
    private Integer page = 0;
    @Builder.Default
    private Integer size = 20;
}

