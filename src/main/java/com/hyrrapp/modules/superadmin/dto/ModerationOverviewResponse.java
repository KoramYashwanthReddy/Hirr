package com.hyrrapp.modules.superadmin.dto;

import com.hyrrapp.common.api.PageResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModerationOverviewResponse {
    private ModerationStatsResponse stats;
    private PageResponse<ModerationReportResponse> reports;
}
