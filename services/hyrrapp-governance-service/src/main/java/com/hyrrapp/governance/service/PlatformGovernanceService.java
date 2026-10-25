package com.hyrrapp.governance.service;

import com.hyrrapp.governance.dto.PlatformSettingsResponse;
import com.hyrrapp.governance.dto.SystemHealthResponse;
import com.hyrrapp.governance.dto.UpdatePlatformSettingsRequest;

public interface PlatformGovernanceService {

    PlatformSettingsResponse getPlatformSettings();

    PlatformSettingsResponse updatePlatformSettings(UpdatePlatformSettingsRequest request, String actor);

    SystemHealthResponse getSystemHealth();
}
