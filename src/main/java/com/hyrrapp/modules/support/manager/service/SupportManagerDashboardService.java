package com.hyrrapp.modules.support.manager.service;

import com.hyrrapp.modules.support.manager.dto.*;

import java.util.List;

public interface SupportManagerDashboardService {

    SupportManagerDashboardSummaryDto getDashboardSummary(String companyScope);

    List<TeamOperationalSummaryDto> getTeamsOverview(String departmentId, String companyScope);

    List<QueueOperationalSummaryDto> getQueuesOverview(String departmentId, String companyScope);

    List<ManagerAttentionItemDto> getAttentionItems(String departmentId, String priority, AttentionItemType itemType, String companyScope);

    List<OperationalActivityEventDto> getRecentOperationalActivity(int limit, String companyScope);

    ManagerAlertThresholdDto getAlertThresholds(String scopeType, String scopeId);

    ManagerAlertThresholdDto updateAlertThresholds(String scopeType, String scopeId, UpdateManagerThresholdRequest request, String actingAdmin);

    List<ManagerSavedViewDto> getSavedViews(Long managerUserId);

    ManagerSavedViewDto createSavedView(Long managerUserId, CreateManagerSavedViewRequest request);

    void deleteSavedView(String viewId, Long managerUserId);
}

