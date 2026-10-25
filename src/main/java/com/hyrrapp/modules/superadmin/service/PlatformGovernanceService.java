package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.*;
import com.hyrrapp.modules.superadmin.entity.PlatformAsset;
import com.hyrrapp.modules.superadmin.entity.PlatformResetRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface PlatformGovernanceService {

    PlatformSettingsResponse getPlatformSettings();

    PlatformSettingsResponse updatePlatformSettings(UpdatePlatformSettingsRequest request, String actorEmail);

    PlatformMaintenanceDto getMaintenanceState();

    PlatformMaintenanceDto toggleMaintenance(ToggleMaintenanceRequest request, String actorEmail);

    boolean isMaintenanceActive();

    PlatformOperationResponseDto triggerOperation(TriggerPlatformOperationRequest request, String actorEmail);

    PageResponse<PlatformOperationResponseDto> getRecentOperations(Pageable pageable);

    PlatformOperationResponseDto getOperationByRef(String operationRef);

    PlatformOperationResponseDto cancelOperation(String operationRef, String actorEmail);

    PlatformAsset registerAsset(RegisterAssetRequest request, String actorEmail);

    List<PlatformAsset> getAssets();

    PlatformResetRequest createResetRequest(CreateResetRequestDto request, String actorEmail);

    PageResponse<PlatformResetRequest> getResetRequests(Pageable pageable);
}
