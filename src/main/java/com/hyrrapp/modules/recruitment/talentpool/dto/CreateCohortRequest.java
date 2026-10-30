package com.hyrrapp.modules.recruitment.talentpool.dto;

import com.hyrrapp.modules.recruitment.talentpool.entity.CohortType;
import com.hyrrapp.modules.recruitment.talentpool.entity.NoteVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCohortRequest {

    @NotBlank(message = "Cohort name is required")
    @Size(max = 150, message = "Cohort name must not exceed 150 characters")
    private String cohortName;

    private String description;

    private CohortType cohortType;

    private CohortSearchCriteria criteria;

    private Long poolId;

    private NoteVisibility sharingScope;
}

