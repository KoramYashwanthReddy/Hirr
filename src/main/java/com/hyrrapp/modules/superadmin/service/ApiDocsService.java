package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.ApiEndpointDto;
import com.hyrrapp.modules.superadmin.dto.ApiDocsStatsDto;
import com.hyrrapp.modules.superadmin.dto.RecentApiActivityDto;

import java.util.List;

public interface ApiDocsService {
    PageResponse<ApiEndpointDto> getEndpoints(int page, int size, String query, String method, String resource, String auth);
    ApiDocsStatsDto getStats();
    List<RecentApiActivityDto> getRecentActivity();
    ApiEndpointDto getEndpointById(Long id);
    String generateOpenApiSpec();
}
