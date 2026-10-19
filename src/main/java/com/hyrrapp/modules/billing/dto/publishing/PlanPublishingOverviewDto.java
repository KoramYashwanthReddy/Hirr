package com.hyrrapp.modules.billing.dto.publishing;

import com.hyrrapp.modules.billing.dto.PlanVersionDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanPublishingOverviewDto {
    private long totalPlans;
    private long publishedPlans;
    private long draftPlans;
    private long pendingApprovalPlans;
    private long scheduledPlans;
    private long deprecatedPlans;
    private long retiredPlans;

    @Builder.Default
    private List<PlanVersionDto> recentPublications = new ArrayList<>();

    @Builder.Default
    private List<String> healthWarnings = new ArrayList<>();
}
