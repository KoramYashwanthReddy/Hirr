package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.*;
import org.springframework.data.domain.Pageable;

public interface SuperAdminModerationService {
    ModerationOverviewResponse getModerationOverview(String query, String tab, Pageable pageable);
    PageResponse<ModerationReportResponse> getModerationReports(String query, String tab, Pageable pageable);
    ModerationReportResponse getModerationReportById(String idOrCode);
    ModerationReportResponse updateModerationReport(String idOrCode, UpdateModerationReportRequest request, String actor);
    ModerationStatsResponse getModerationStats();
    ModerationSettingsDto getModerationSettings();
    ModerationSettingsDto updateModerationSettings(ModerationSettingsDto dto, String actor);
}
