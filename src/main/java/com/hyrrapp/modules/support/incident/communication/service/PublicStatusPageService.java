package com.hyrrapp.modules.support.incident.communication.service;

import com.hyrrapp.modules.support.incident.communication.dto.PublicIncidentAdvisoryResponse;
import com.hyrrapp.modules.support.incident.communication.dto.PublicServiceStatusOverviewResponse;

public interface PublicStatusPageService {

    PublicServiceStatusOverviewResponse getPublicStatusOverview();

    PublicIncidentAdvisoryResponse getPublicIncidentAdvisory(String communicationReference);
}

