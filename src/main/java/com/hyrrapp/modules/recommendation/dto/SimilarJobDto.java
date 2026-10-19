package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight similarity recommendation DTO for related job discovery drawers.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SimilarJobDto {

    private Long jobId;
    private String title;
    private Long companyId;
    private String companyName;
    private String companyLogoUrl;
    private String location;
    private String workMode;
    private String employmentType;
    private String salaryRange;
    private Integer similarityScore;

    @Builder.Default
    private List<String> commonSkills = new ArrayList<>();

    private String similarityReason;
    private LocalDateTime recommendedAt;
}
