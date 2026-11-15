package com.hyrrapp.modules.support.incident.communication.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.communication.dto.IncidentServiceStatusResponse;
import com.hyrrapp.modules.support.incident.communication.dto.UpdateServiceStatusRequest;

import java.util.List;

public interface IncidentServiceStatusService {

    List<IncidentServiceStatusResponse> getAllServiceStatuses(UserPrincipal principal);

    IncidentServiceStatusResponse getServiceStatusByName(String serviceName, UserPrincipal principal);

    IncidentServiceStatusResponse updateServiceStatus(UpdateServiceStatusRequest req, UserPrincipal principal);
}

