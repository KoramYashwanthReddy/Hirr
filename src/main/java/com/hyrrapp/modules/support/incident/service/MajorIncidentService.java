package com.hyrrapp.modules.support.incident.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface MajorIncidentService {

    MajorIncidentResponse createMajorIncident(CreateMajorIncidentRequest request, UserPrincipal principal);

    MajorIncidentResponse getMajorIncidentById(Long id, UserPrincipal principal);

    MajorIncidentResponse getMajorIncidentByReference(String reference, UserPrincipal principal);

    MajorIncidentDetailResponse getMajorIncidentDetail(Long id, UserPrincipal principal);

    MajorIncidentResponse updateMajorIncident(Long id, UpdateMajorIncidentRequest request, UserPrincipal principal);

    Page<MajorIncidentResponse> searchIncidents(
            String keyword,
            String severity,
            String status,
            String category,
            String commanderId,
            Pageable pageable,
            UserPrincipal principal
    );

    MajorIncidentDashboardOverviewDto getDashboardOverview(UserPrincipal principal);
}

