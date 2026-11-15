package com.hyrrapp.modules.support.notification.service;

import com.hyrrapp.modules.support.notification.dto.NotificationPolicyDto;
import com.hyrrapp.modules.support.notification.dto.NotificationPreferenceDto;
import com.hyrrapp.modules.support.notification.dto.UpdatePreferenceRequest;
import com.hyrrapp.modules.support.notification.entity.NotificationPreferenceEntity;

import java.time.Instant;
import java.util.List;

public interface NotificationPreferenceService {
    List<NotificationPreferenceDto> getPreferencesForUser(Long userId);
    NotificationPreferenceDto updatePreference(Long userId, UpdatePreferenceRequest request);
    List<NotificationPolicyDto> getAllPolicies();
    boolean isCategoryMandatory(String category);
    boolean isQuietHoursActive(NotificationPreferenceEntity preference, Instant now);
    NotificationPreferenceEntity getOrCreatePreference(Long userId, String category);
}

