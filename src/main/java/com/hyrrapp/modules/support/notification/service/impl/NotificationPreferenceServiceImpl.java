package com.hyrrapp.modules.support.notification.service.impl;

import com.hyrrapp.modules.support.notification.dto.NotificationPolicyDto;
import com.hyrrapp.modules.support.notification.dto.NotificationPreferenceDto;
import com.hyrrapp.modules.support.notification.dto.UpdatePreferenceRequest;
import com.hyrrapp.modules.support.notification.entity.NotificationPolicyEntity;
import com.hyrrapp.modules.support.notification.entity.NotificationPreferenceEntity;
import com.hyrrapp.modules.support.notification.repository.NotificationPolicyRepository;
import com.hyrrapp.modules.support.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.support.notification.service.NotificationPreferenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationPreferenceServiceImpl implements NotificationPreferenceService {

    private final NotificationPreferenceRepository preferenceRepository;
    private final NotificationPolicyRepository policyRepository;

    private static final List<String> DEFAULT_CATEGORIES = List.of(
            "TICKET_LIFECYCLE",
            "AUTOMATION_DISPATCH",
            "SLA_BREACH",
            "AGENT_ASSIGNMENT",
            "INCIDENT_UPDATE",
            "SECURITY_COMPLIANCE",
            "SYSTEM_ALERT"
    );

    @Override
    @Transactional
    public List<NotificationPreferenceDto> getPreferencesForUser(Long userId) {
        List<NotificationPreferenceEntity> existing = preferenceRepository.findByUserId(userId);
        Map<String, NotificationPreferenceEntity> byCat = existing.stream()
                .collect(Collectors.toMap(NotificationPreferenceEntity::getCategory, p -> p, (a, b) -> a));

        List<NotificationPreferenceDto> result = new ArrayList<>();
        for (String cat : DEFAULT_CATEGORIES) {
            NotificationPreferenceEntity pref = byCat.get(cat);
            if (pref == null) {
                pref = getOrCreatePreference(userId, cat);
            }
            boolean isMandatory = isCategoryMandatory(cat);
            result.add(toDto(pref, isMandatory));
        }
        return result;
    }

    @Override
    @Transactional
    public NotificationPreferenceDto updatePreference(Long userId, UpdatePreferenceRequest request) {
        String category = request.getCategory();
        boolean isMandatory = isCategoryMandatory(category);

        NotificationPreferenceEntity entity = getOrCreatePreference(userId, category);

        if (isMandatory) {
            // Mandatory category override: cannot disable channels
            if ((request.getChannelInApp() != null && !request.getChannelInApp()) ||
                (request.getChannelEmail() != null && !request.getChannelEmail())) {
                log.warn("Attempt to suppress mandatory notification category {} rejected for user {}", category, userId);
                throw new IllegalArgumentException("Cannot suppress delivery for mandatory category: " + category);
            }
        }

        if (request.getChannelInApp() != null) entity.setChannelInApp(request.getChannelInApp());
        if (request.getChannelEmail() != null) entity.setChannelEmail(request.getChannelEmail());
        if (request.getQuietHoursEnabled() != null) entity.setQuietHoursEnabled(request.getQuietHoursEnabled());
        if (request.getQuietHoursStart() != null) entity.setQuietHoursStart(request.getQuietHoursStart());
        if (request.getQuietHoursEnd() != null) entity.setQuietHoursEnd(request.getQuietHoursEnd());
        if (request.getTimezone() != null) entity.setTimezone(request.getTimezone());

        NotificationPreferenceEntity saved = preferenceRepository.save(entity);
        return toDto(saved, isMandatory);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationPolicyDto> getAllPolicies() {
        return policyRepository.findAll().stream().map(p -> NotificationPolicyDto.builder()
                .policyId(p.getPolicyId())
                .category(p.getCategory())
                .isMandatory(p.getIsMandatory())
                .allowedChannels(p.getAllowedChannels() != null ? Arrays.asList(p.getAllowedChannels().split(",")) : List.of("IN_APP", "EMAIL"))
                .enforceDelivery(p.getEnforceDelivery())
                .description(p.getDescription())
                .updatedBy(p.getUpdatedBy())
                .updatedAt(p.getUpdatedAt())
                .build()).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isCategoryMandatory(String category) {
        if ("SECURITY_COMPLIANCE".equalsIgnoreCase(category) || "SYSTEM_ALERT".equalsIgnoreCase(category)) {
            return true;
        }
        return policyRepository.findByCategory(category)
                .map(NotificationPolicyEntity::getIsMandatory)
                .orElse(false);
    }

    @Override
    public boolean isQuietHoursActive(NotificationPreferenceEntity pref, Instant now) {
        if (pref == null || !Boolean.TRUE.equals(pref.getQuietHoursEnabled())) {
            return false;
        }
        LocalTime start = pref.getQuietHoursStart();
        LocalTime end = pref.getQuietHoursEnd();
        if (start == null || end == null) {
            return false;
        }

        ZoneId zoneId;
        try {
            zoneId = ZoneId.of(pref.getTimezone() != null ? pref.getTimezone() : "UTC");
        } catch (Exception e) {
            zoneId = ZoneId.of("UTC");
        }

        LocalTime currentLocalTime = ZonedDateTime.ofInstant(now != null ? now : Instant.now(), zoneId).toLocalTime();

        if (start.isBefore(end)) {
            // Standard range e.g. 13:00 to 17:00
            return !currentLocalTime.isBefore(start) && currentLocalTime.isBefore(end);
        } else {
            // Overnight range e.g. 22:00 to 07:00
            return !currentLocalTime.isBefore(start) || currentLocalTime.isBefore(end);
        }
    }

    @Override
    @Transactional
    public NotificationPreferenceEntity getOrCreatePreference(Long userId, String category) {
        return preferenceRepository.findByUserIdAndCategory(userId, category)
                .orElseGet(() -> {
                    NotificationPreferenceEntity newPref = NotificationPreferenceEntity.builder()
                            .preferenceId("SNP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                            .userId(userId)
                            .category(category)
                            .channelInApp(true)
                            .channelEmail(true)
                            .quietHoursEnabled(false)
                            .timezone("UTC")
                            .build();
                    return preferenceRepository.save(newPref);
                });
    }

    private NotificationPreferenceDto toDto(NotificationPreferenceEntity pref, boolean isMandatory) {
        return NotificationPreferenceDto.builder()
                .preferenceId(pref.getPreferenceId())
                .userId(pref.getUserId())
                .companyId(pref.getCompanyId())
                .category(pref.getCategory())
                .channelInApp(pref.getChannelInApp())
                .channelEmail(pref.getChannelEmail())
                .quietHoursEnabled(pref.getQuietHoursEnabled())
                .quietHoursStart(pref.getQuietHoursStart())
                .quietHoursEnd(pref.getQuietHoursEnd())
                .timezone(pref.getTimezone())
                .isMandatory(isMandatory)
                .updatedAt(pref.getUpdatedAt())
                .build();
    }
}

