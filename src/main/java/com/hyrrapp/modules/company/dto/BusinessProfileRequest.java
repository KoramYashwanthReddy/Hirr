package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.HiringModel;
import com.hyrrapp.modules.company.entity.HiringRegion;
import com.hyrrapp.modules.company.entity.JobCategory;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BusinessProfileRequest {

    private String companyStructure;

    private String annualHiringVolume;

    @Min(value = 1, message = "Expected recruiters must be at least 1")
    @Builder.Default
    private Integer expectedRecruiters = 1;

    @Min(value = 0, message = "Expected hiring managers must be non-negative")
    @Builder.Default
    private Integer expectedHiringManagers = 0;

    @Min(value = 1, message = "Expected interviewers must be at least 1")
    @Builder.Default
    private Integer expectedInterviewers = 1;

    private List<HiringRegion> primaryHiringRegions;

    private HiringModel primaryHiringModel;

    private List<JobCategory> primaryJobCategories;
}
