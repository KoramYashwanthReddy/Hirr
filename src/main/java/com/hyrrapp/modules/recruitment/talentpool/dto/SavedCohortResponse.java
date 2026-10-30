package com.hyrrapp.modules.recruitment.talentpool.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SavedCohortResponse {

    private Long id;
    private Long companyId;
    private String cohortName;
    private String description;
    private String cohortType;
    private CohortSearchCriteria criteria;
    private Long poolId;
    private String poolName;
    private String sharingScope;
    private String status;
    private Long createdByUserId;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

