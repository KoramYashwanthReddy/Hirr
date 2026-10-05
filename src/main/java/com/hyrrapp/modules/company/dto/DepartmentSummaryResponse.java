package com.hyrrapp.modules.company.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DepartmentSummaryResponse {
    private long totalDepartments;
    private long activeDepartments;
    private long totalHeadcount;
    private long openRequisitions;
    private long pipelineCandidates;
    private long totalRequisitionQuota;
    private long activeCostCenters;
    private long operationalDivisions;
}
