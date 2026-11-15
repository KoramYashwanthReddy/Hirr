package com.hyrrapp.modules.support.incident.communication.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.communication.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface IncidentRecoveryUpdateService {

    IncidentRecoveryUpdateResponse createRecoveryUpdate(CreateRecoveryUpdateRequest req, UserPrincipal principal);

    IncidentRecoveryUpdateResponse getRecoveryUpdateById(Long id, UserPrincipal principal);

    List<IncidentRecoveryUpdateResponse> getRecoveryUpdatesByIncidentId(Long incidentId, UserPrincipal principal);

    Page<IncidentRecoveryUpdateResponse> searchRecoveryUpdates(Long incidentId, String stage, String status, String visibility, Pageable pageable, UserPrincipal principal);

    IncidentRecoveryUpdateResponse updateRecoveryUpdate(Long id, UpdateRecoveryUpdateRequest req, UserPrincipal principal);

    IncidentRecoveryUpdateResponse publishRecoveryUpdate(Long id, PublishRecoveryUpdateRequest req, UserPrincipal principal);
}

