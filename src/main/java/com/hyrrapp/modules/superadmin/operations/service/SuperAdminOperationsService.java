package com.hyrrapp.modules.superadmin.operations.service;

import com.hyrrapp.modules.superadmin.operations.dto.*;

import java.util.List;

public interface SuperAdminOperationsService {

    OperationsSummaryDto getOperationsSummary();

    List<PrivilegedAccessSummaryDto> getPrivilegedAccessOverview();

    boolean toggleEmergencyControl(EmergencyControlToggleRequest request, String actorEmail, String ipAddress);
}

