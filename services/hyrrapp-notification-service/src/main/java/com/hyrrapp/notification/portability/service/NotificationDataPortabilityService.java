package com.hyrrapp.notification.portability.service;

import com.hyrrapp.notification.portability.dto.TenantImportResultDto;
import com.hyrrapp.notification.portability.dto.TenantPortabilityPackageDto;
import com.hyrrapp.notification.portability.dto.UserPortabilityPackageDto;

public interface NotificationDataPortabilityService {

    UserPortabilityPackageDto exportUserData(Long userId, String actor);

    TenantPortabilityPackageDto exportTenantData(Long tenantId, String actor);

    TenantImportResultDto validateTenantPackage(TenantPortabilityPackageDto packageDto);

    TenantImportResultDto importTenantData(Long targetTenantId, TenantPortabilityPackageDto packageDto, String actor);

    String calculatePayloadChecksum(Object payload);
}

