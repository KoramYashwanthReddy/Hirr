package com.hyrrapp.notification.featureflag;

import com.hyrrapp.notification.featureflag.dto.*;

import java.util.List;

public interface NotificationFeatureFlagService {

    boolean isEnabled(String flagKey);

    boolean isEnabled(String flagKey, Long tenantId);

    FeatureFlagEvaluationResult evaluate(String flagKey, Long tenantId);

    List<FeatureFlagDto> listFlags();

    FeatureFlagDto getFlag(String flagKey);

    FeatureFlagDto createFlag(CreateFeatureFlagRequest request, String actor);

    FeatureFlagDto updateFlag(String flagKey, UpdateFeatureFlagRequest request, String actor);

    void emergencyDisable(String flagKey, String actor, String reason);

    void restoreFromEmergency(String flagKey, String actor, String reason);

    void setTenantOverride(String flagKey, Long tenantId, boolean enabled, String actor, String reason);

    void removeTenantOverride(String flagKey, Long tenantId, String actor, String reason);

    void adjustRolloutPercentage(String flagKey, int percentage, String actor, String reason);

    List<FeatureFlagAuditDto> getFlagAudits(String flagKey);

    List<NotificationTenantOverrideEntity> getTenantOverrides(String flagKey);
}

