package com.hyrrapp.notification.portability.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.notification.automation.NotificationAutomationRule;
import com.hyrrapp.notification.automation.NotificationAutomationRuleRepository;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.feedback.NotificationFeedback;
import com.hyrrapp.notification.entity.NotificationPreference;
import com.hyrrapp.notification.entity.NotificationPushSubscription;
import com.hyrrapp.notification.entity.PushSubscriptionStatus;
import com.hyrrapp.notification.feedback.NotificationFeedbackRepository;
import com.hyrrapp.notification.portability.dto.PortabilityPackageType;
import com.hyrrapp.notification.portability.dto.TenantImportResultDto;
import com.hyrrapp.notification.portability.dto.TenantPortabilityPackageDto;
import com.hyrrapp.notification.portability.dto.UserPortabilityPackageDto;
import com.hyrrapp.notification.portability.entity.NotificationDataPortabilityAuditEntity;
import com.hyrrapp.notification.portability.repository.NotificationDataPortabilityAuditRepository;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationPushSubscriptionRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.tenantconfig.catalog.TenantCustomizationCatalog;
import com.hyrrapp.notification.tenantconfig.entity.NotificationTenantConfigurationEntity;
import com.hyrrapp.notification.tenantconfig.repository.NotificationTenantConfigurationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDataPortabilityServiceImpl implements NotificationDataPortabilityService {

    private final NotificationPreferenceRepository preferenceRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationFeedbackRepository feedbackRepository;
    private final NotificationPushSubscriptionRepository pushSubscriptionRepository;
    private final NotificationTenantConfigurationRepository tenantConfigurationRepository;
    private final NotificationAutomationRuleRepository automationRuleRepository;
    private final NotificationDataPortabilityAuditRepository auditRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public UserPortabilityPackageDto exportUserData(Long userId, String actor) {
        log.info("Initiating user data portability export for userId={}", userId);

        Map<String, Object> preferencesMap = new LinkedHashMap<>();
        preferenceRepository.findByUserId(userId).ifPresent(pref -> {
            preferencesMap.put("enabled", pref.isEnabled());
            preferencesMap.put("applicationNotificationsEnabled", pref.isApplicationNotificationsEnabled());
            preferencesMap.put("applicationStatusNotificationsEnabled", pref.isApplicationStatusNotificationsEnabled());
            preferencesMap.put("interviewNotificationsEnabled", pref.isInterviewNotificationsEnabled());
            preferencesMap.put("interviewReminderNotificationsEnabled", pref.isInterviewReminderNotificationsEnabled());
            preferencesMap.put("generalNotificationsEnabled", pref.isGeneralNotificationsEnabled());
            preferencesMap.put("emailNotificationsEnabled", pref.isEmailNotificationsEnabled());
            preferencesMap.put("inAppNotificationsEnabled", pref.isInAppNotificationsEnabled());
            preferencesMap.put("verificationNotificationsEnabled", pref.isVerificationNotificationsEnabled());
            preferencesMap.put("deadlineReminderNotificationsEnabled", pref.isDeadlineReminderNotificationsEnabled());
            preferencesMap.put("calendarEventNotificationsEnabled", pref.isCalendarEventNotificationsEnabled());
            preferencesMap.put("calendarReminderNotificationsEnabled", pref.isCalendarReminderNotificationsEnabled());
            preferencesMap.put("calendarReminderLeadTimeMinutes", pref.getCalendarReminderLeadTimeMinutes());
            preferencesMap.put("quietHoursEnabled", pref.isQuietHoursEnabled());
            preferencesMap.put("quietHoursStart", pref.getQuietHoursStart());
            preferencesMap.put("quietHoursEnd", pref.getQuietHoursEnd());
            preferencesMap.put("timezone", pref.getTimezone());
            preferencesMap.put("digestEnabled", pref.isDigestEnabled());
            preferencesMap.put("digestFrequency", pref.getDigestFrequency());
        });

        Page<Notification> notificationPage = notificationRepository.findByUserId(userId, PageRequest.of(0, 500));
        List<Map<String, Object>> notifList = new ArrayList<>();
        for (Notification n : notificationPage.getContent()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", n.getId());
            item.put("title", n.getTitle());
            item.put("message", n.getMessage());
            item.put("type", n.getType() != null ? n.getType().name() : null);
            item.put("channel", n.getChannel() != null ? n.getChannel().name() : null);
            item.put("status", n.getStatus() != null ? n.getStatus().name() : null);
            item.put("lifecycleStatus", n.getLifecycleStatus() != null ? n.getLifecycleStatus().name() : null);
            item.put("createdAt", n.getCreatedAt() != null ? n.getCreatedAt().toString() : null);
            item.put("readAt", n.getReadAt() != null ? n.getReadAt().toString() : null);
            notifList.add(item);
        }

        List<NotificationFeedback> feedbackList = feedbackRepository.findByUserId(userId);
        List<Map<String, Object>> feedbackExport = new ArrayList<>();
        for (NotificationFeedback fb : feedbackList) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("notificationId", fb.getNotificationId());
            item.put("feedbackType", fb.getFeedbackType() != null ? fb.getFeedbackType().name() : null);
            item.put("comment", fb.getComment());
            item.put("status", fb.getStatus() != null ? fb.getStatus().name() : null);
            item.put("createdAt", fb.getCreatedAt() != null ? fb.getCreatedAt().toString() : null);
            feedbackExport.add(item);
        }

        List<NotificationPushSubscription> activeSubs = pushSubscriptionRepository.findByUserIdAndStatus(userId, PushSubscriptionStatus.ACTIVE);
        List<Map<String, Object>> pushExport = new ArrayList<>();
        for (NotificationPushSubscription s : activeSubs) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("endpoint", s.getEndpoint());
            item.put("status", s.getStatus() != null ? s.getStatus().name() : null);
            item.put("userAgent", s.getUserAgent());
            item.put("createdAt", s.getCreatedAt() != null ? s.getCreatedAt().toString() : null);
            pushExport.add(item);
        }

        int totalRecords = (preferencesMap.isEmpty() ? 0 : 1) + notifList.size() + feedbackExport.size() + pushExport.size();

        UserPortabilityPackageDto packageDto = UserPortabilityPackageDto.builder()
                .formatVersion("1.0")
                .exportedAt(LocalDateTime.now())
                .userId(userId)
                .preferences(preferencesMap)
                .notifications(notifList)
                .feedback(feedbackExport)
                .activePushSubscriptions(pushExport)
                .totalRecords(totalRecords)
                .build();

        String checksum = calculatePayloadChecksum(packageDto);
        packageDto.setChecksum(checksum);

        auditRepository.save(NotificationDataPortabilityAuditEntity.builder()
                .packageType(PortabilityPackageType.USER_DATA.name())
                .action("EXPORT")
                .actor(actor != null ? actor : "USER_" + userId)
                .userId(userId)
                .recordCount(totalRecords)
                .checksum(checksum)
                .formatVersion("1.0")
                .status("SUCCESS")
                .build());

        return packageDto;
    }

    @Override
    @Transactional(readOnly = true)
    public TenantPortabilityPackageDto exportTenantData(Long tenantId, String actor) {
        log.info("Initiating tenant notification configuration export for tenantId={}", tenantId);

        Map<String, Object> configMap = new LinkedHashMap<>();
        tenantConfigurationRepository.findByTenantId(tenantId).ifPresent(cfg -> {
            configMap.put("defaultLocale", cfg.getDefaultLocale());
            configMap.put("reminderLeadTimeMinutes", cfg.getReminderLeadTimeMinutes());
            configMap.put("senderDisplayName", cfg.getSenderDisplayName());
            configMap.put("replyToEmail", cfg.getReplyToEmail());
            configMap.put("logoUrl", cfg.getLogoUrl());
            configMap.put("primaryBrandColorHex", cfg.getPrimaryBrandColorHex());
            configMap.put("emailChannelEnabled", cfg.getEmailChannelEnabled());
            configMap.put("inAppChannelEnabled", cfg.getInAppChannelEnabled());
            configMap.put("smsChannelEnabled", cfg.getSmsChannelEnabled());
            configMap.put("webhookChannelEnabled", cfg.getWebhookChannelEnabled());
            configMap.put("quietHoursEnabled", cfg.getQuietHoursEnabled());
            configMap.put("quietHoursStart", cfg.getQuietHoursStart());
            configMap.put("quietHoursEnd", cfg.getQuietHoursEnd());
            configMap.put("timezone", cfg.getTimezone());
            configMap.put("digestFrequency", cfg.getDigestFrequency());
            configMap.put("permittedCategories", cfg.getPermittedCategories());
        });

        List<NotificationAutomationRule> rules = automationRuleRepository.findByTenantId(tenantId);
        List<Map<String, Object>> ruleList = new ArrayList<>();
        for (NotificationAutomationRule r : rules) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("ruleKey", r.getRuleKey());
            item.put("ruleName", r.getRuleName());
            item.put("description", r.getDescription());
            item.put("triggerType", r.getTriggerType() != null ? r.getTriggerType().name() : null);
            item.put("triggerEventType", r.getTriggerEventType());
            item.put("status", r.getStatus() != null ? r.getStatus().name() : null);
            ruleList.add(item);
        }

        int totalRecords = (configMap.isEmpty() ? 0 : 1) + ruleList.size();

        TenantPortabilityPackageDto packageDto = TenantPortabilityPackageDto.builder()
                .formatVersion("1.0")
                .exportedAt(LocalDateTime.now())
                .tenantId(tenantId)
                .configuration(configMap)
                .automationRules(ruleList)
                .totalRecords(totalRecords)
                .build();

        String checksum = calculatePayloadChecksum(packageDto);
        packageDto.setChecksum(checksum);

        auditRepository.save(NotificationDataPortabilityAuditEntity.builder()
                .packageType(PortabilityPackageType.TENANT_CONFIGURATION.name())
                .action("EXPORT")
                .actor(actor != null ? actor : "TENANT_ADMIN")
                .tenantId(tenantId)
                .recordCount(totalRecords)
                .checksum(checksum)
                .formatVersion("1.0")
                .status("SUCCESS")
                .build());

        return packageDto;
    }

    @Override
    public TenantImportResultDto validateTenantPackage(TenantPortabilityPackageDto packageDto) {
        if (packageDto == null) {
            return TenantImportResultDto.builder()
                    .success(false)
                    .message("Package payload cannot be null")
                    .checksumVerified(false)
                    .build();
        }

        List<String> errors = new ArrayList<>();

        if (!"1.0".equals(packageDto.getFormatVersion())) {
            errors.add("Unsupported format version: " + packageDto.getFormatVersion() + ". Expected: 1.0");
        }

        if (packageDto.getTenantId() == null) {
            errors.add("Missing tenantId in package metadata");
        }

        String claimedChecksum = packageDto.getChecksum();
        if (claimedChecksum == null || claimedChecksum.isBlank()) {
            errors.add("Missing package integrity checksum");
        } else {
            String expectedChecksum = calculatePayloadChecksum(packageDto);
            if (!claimedChecksum.equalsIgnoreCase(expectedChecksum)) {
                errors.add("Integrity checksum mismatch. Package may have been tampered with or corrupted.");
            }
        }

        Map<String, Object> config = packageDto.getConfiguration();
        if (config != null) {
            String color = (String) config.get("primaryBrandColorHex");
            if (color != null && !TenantCustomizationCatalog.isValidHexColor(color)) {
                errors.add("Invalid primaryBrandColorHex: " + color);
            }

            Integer leadTime = (Integer) config.get("reminderLeadTimeMinutes");
            if (leadTime != null && (leadTime < 5 || leadTime > 10080)) {
                errors.add("Invalid reminderLeadTimeMinutes: " + leadTime + ". Must be between 5 and 10080");
            }
        }

        boolean valid = errors.isEmpty();
        return TenantImportResultDto.builder()
                .success(valid)
                .tenantId(packageDto.getTenantId())
                .checksumVerified(claimedChecksum != null && claimedChecksum.equalsIgnoreCase(calculatePayloadChecksum(packageDto)))
                .message(valid ? "Package integrity and schema validation succeeded" : "Package validation failed with " + errors.size() + " issue(s)")
                .validationErrors(errors)
                .build();
    }

    @Override
    @Transactional
    public TenantImportResultDto importTenantData(Long targetTenantId, TenantPortabilityPackageDto packageDto, String actor) {
        if (targetTenantId == null) {
            throw new BadRequestException("Target tenantId is required for import");
        }

        if (packageDto.getTenantId() != null && !packageDto.getTenantId().equals(targetTenantId)) {
            String err = "Cross-tenant import rejected: package belongs to tenant " + packageDto.getTenantId() + " but target is " + targetTenantId;
            auditRepository.save(NotificationDataPortabilityAuditEntity.builder()
                    .packageType(PortabilityPackageType.TENANT_CONFIGURATION.name())
                    .action("IMPORT")
                    .actor(actor != null ? actor : "TENANT_ADMIN")
                    .tenantId(targetTenantId)
                    .recordCount(0)
                    .status("REJECTED")
                    .errorMessage(err)
                    .build());
            throw new AccessDeniedException(err);
        }

        TenantImportResultDto validation = validateTenantPackage(packageDto);
        if (!validation.isSuccess()) {
            String errorMsg = String.join("; ", validation.getValidationErrors());
            auditRepository.save(NotificationDataPortabilityAuditEntity.builder()
                    .packageType(PortabilityPackageType.TENANT_CONFIGURATION.name())
                    .action("IMPORT")
                    .actor(actor != null ? actor : "TENANT_ADMIN")
                    .tenantId(targetTenantId)
                    .recordCount(0)
                    .status("FAILED")
                    .errorMessage(errorMsg)
                    .build());
            throw new BadRequestException("Import validation failed: " + errorMsg);
        }

        int recordsImported = 0;
        Map<String, Object> config = packageDto.getConfiguration();
        if (config != null && !config.isEmpty()) {
            NotificationTenantConfigurationEntity entity = tenantConfigurationRepository.findByTenantId(targetTenantId)
                    .orElseGet(() -> NotificationTenantConfigurationEntity.builder().tenantId(targetTenantId).build());

            if (config.containsKey("defaultLocale")) entity.setDefaultLocale((String) config.get("defaultLocale"));
            if (config.containsKey("reminderLeadTimeMinutes")) entity.setReminderLeadTimeMinutes((Integer) config.get("reminderLeadTimeMinutes"));
            if (config.containsKey("senderDisplayName")) entity.setSenderDisplayName((String) config.get("senderDisplayName"));
            if (config.containsKey("replyToEmail")) entity.setReplyToEmail((String) config.get("replyToEmail"));
            if (config.containsKey("logoUrl")) entity.setLogoUrl((String) config.get("logoUrl"));
            if (config.containsKey("primaryBrandColorHex")) entity.setPrimaryBrandColorHex((String) config.get("primaryBrandColorHex"));
            if (config.containsKey("emailChannelEnabled")) entity.setEmailChannelEnabled((Boolean) config.get("emailChannelEnabled"));
            if (config.containsKey("inAppChannelEnabled")) entity.setInAppChannelEnabled((Boolean) config.get("inAppChannelEnabled"));
            if (config.containsKey("smsChannelEnabled")) entity.setSmsChannelEnabled((Boolean) config.get("smsChannelEnabled"));
            if (config.containsKey("webhookChannelEnabled")) entity.setWebhookChannelEnabled((Boolean) config.get("webhookChannelEnabled"));
            if (config.containsKey("quietHoursEnabled")) entity.setQuietHoursEnabled((Boolean) config.get("quietHoursEnabled"));
            if (config.containsKey("quietHoursStart")) entity.setQuietHoursStart((String) config.get("quietHoursStart"));
            if (config.containsKey("quietHoursEnd")) entity.setQuietHoursEnd((String) config.get("quietHoursEnd"));
            if (config.containsKey("timezone")) entity.setTimezone((String) config.get("timezone"));
            if (config.containsKey("digestFrequency")) entity.setDigestFrequency((String) config.get("digestFrequency"));
            if (config.containsKey("permittedCategories")) entity.setPermittedCategories((String) config.get("permittedCategories"));

            entity.setUpdatedAt(LocalDateTime.now());
            entity.setUpdatedBy(actor != null ? actor : "PORTABILITY_IMPORT");
            entity.setChangeReason("Rehydrated via Tenant Data Portability Import");

            tenantConfigurationRepository.save(entity);
            recordsImported++;
        }

        auditRepository.save(NotificationDataPortabilityAuditEntity.builder()
                .packageType(PortabilityPackageType.TENANT_CONFIGURATION.name())
                .action("IMPORT")
                .actor(actor != null ? actor : "TENANT_ADMIN")
                .tenantId(targetTenantId)
                .recordCount(recordsImported)
                .checksum(packageDto.getChecksum())
                .formatVersion("1.0")
                .status("SUCCESS")
                .build());

        return TenantImportResultDto.builder()
                .success(true)
                .tenantId(targetTenantId)
                .recordsImported(recordsImported)
                .checksumVerified(true)
                .message("Tenant notification configuration successfully rehydrated")
                .build();
    }

    @Override
    public String calculatePayloadChecksum(Object payload) {
        try {
            Map<String, Object> canonical = new TreeMap<>();
            if (payload instanceof TenantPortabilityPackageDto pkg) {
                canonical.put("formatVersion", pkg.getFormatVersion());
                canonical.put("tenantId", pkg.getTenantId());
                canonical.put("configuration", pkg.getConfiguration());
                canonical.put("automationRules", pkg.getAutomationRules());
            } else if (payload instanceof UserPortabilityPackageDto pkg) {
                canonical.put("formatVersion", pkg.getFormatVersion());
                canonical.put("userId", pkg.getUserId());
                canonical.put("preferences", pkg.getPreferences());
                canonical.put("notifications", pkg.getNotifications());
                canonical.put("feedback", pkg.getFeedback());
                canonical.put("activePushSubscriptions", pkg.getActivePushSubscriptions());
            } else {
                canonical.put("payload", payload);
            }

            String json = objectMapper.writeValueAsString(canonical);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(json.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (JsonProcessingException | NoSuchAlgorithmException e) {
            log.error("Failed to compute canonical checksum", e);
            return "CHECKSUM_ERROR";
        }
    }
}

