package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.modules.superadmin.dto.PlatformSettingsResponse;
import com.hyrrapp.modules.superadmin.dto.UpdatePlatformSettingsRequest;

public interface SuperAdminSettingsService {
    PlatformSettingsResponse getPlatformSettings();
    PlatformSettingsResponse updatePlatformSettings(UpdatePlatformSettingsRequest request, String actorEmail);
}
