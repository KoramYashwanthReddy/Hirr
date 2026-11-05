package com.hyrrapp.notification.tenantconfig.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import org.springframework.dao.OptimisticLockingFailureException;
import com.hyrrapp.notification.enforcement.CompanyEntitlementDto;
import com.hyrrapp.notification.enforcement.SubscriptionEntitlementClient;
import com.hyrrapp.notification.featureflag.FeatureFlagEvaluationResult;
import com.hyrrapp.notification.featureflag.NotificationFeatureFlagService;
import com.hyrrapp.notification.redis.NotificationCacheService;
import com.hyrrapp.notification.tenantconfig.catalog.TenantCustomizationCatalog;
import com.hyrrapp.notification.tenantconfig.dto.*;
import com.hyrrapp.notification.tenantconfig.entity.NotificationTenantConfigurationAuditEntity;
import com.hyrrapp.notification.tenantconfig.entity.NotificationTenantConfigurationEntity;
import com.hyrrapp.notification.tenantconfig.repository.NotificationTenantConfigurationAuditRepository;
import com.hyrrapp.notification.tenantconfig.repository.NotificationTenantConfigurationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TenantConfigurationServiceImpl implements TenantConfigurationService {

    public static final String ENTITLEMENT_SMS = "ENT_NOTIFICATION_SMS_REMINDERS";
    public static final String ENTITLEMENT_WEBHOOK = "ENT_NOTIFICATION_OUTBOUND_WEBHOOK";

    private final NotificationTenantConfigurationRepository configRepository;
    private final NotificationTenantConfigurationAuditRepository auditRepository;
    private final TenantCustomizationCatalog catalog;
    private final NotificationCacheService cacheService;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<NotificationFeatureFlagService> featureFlagServiceProvider;
    private final ObjectProvider<SubscriptionEntitlementClient> entitlementClientProvider;

    @Override
    @Transactional(readOnly = true)
    public EffectiveTenantConfigurationDto resolveEffectiveConfiguration(Long tenantId) {
        if (tenantId == null) {
            return buildDefaultEffectiveConfiguration(null);
        }

        // 1. Check cache-aside
        Optional<String> cachedJson = cacheService.getCachedTenantConfigurationJson(tenantId);
        if (cachedJson.isPresent()) {
            try {
                return objectMapper.readValue(cachedJson.get(), EffectiveTenantConfigurationDto.class);
            } catch (Exception ex) {
                log.warn("Failed to deserialize cached tenant config for tenant {}: {}", tenantId, ex.getMessage());
                cacheService.evictTenantConfiguration(tenantId);
            }
        }

        // 2. Fetch from database or inherit defaults
        Optional<NotificationTenantConfigurationEntity> entityOpt = configRepository.findByTenantId(tenantId);
        EffectiveTenantConfigurationDto effective = buildEffectiveConfiguration(tenantId, entityOpt.orElse(null));

        // 3. Populate cache
        try {
            String json = objectMapper.writeValueAsString(effective);
            cacheService.cacheTenantConfigurationJson(tenantId, json);
        } catch (Exception ex) {
            log.warn("Failed to cache tenant configuration for tenant {}: {}", tenantId, ex.getMessage());
        }

        return effective;
    }

    @Override
    @Transactional(readOnly = true)
    public TenantConfigurationDto getTenantOverrides(Long tenantId) {
        if (tenantId == null) {
            throw new BadRequestException("tenantId cannot be null");
        }
        Optional<NotificationTenantConfigurationEntity> entityOpt = configRepository.findByTenantId(tenantId);
        return entityOpt.map(this::toDto).orElseGet(() -> TenantConfigurationDto.builder()
                .tenantId(tenantId)
                .revision(1L)
                .schemaVersion("1.0")
                .build());
    }

    @Override
    @Transactional
    public TenantConfigurationDto updateTenantConfiguration(
            Long tenantId,
            UpdateTenantConfigurationRequest request,
            String actor,
            String reason,
            String correlationId
    ) {
        if (tenantId == null) {
            throw new BadRequestException("tenantId cannot be null");
        }
        catalog.validate(request);

        // Verify entitlements for restricted channels if requested
        if (Boolean.TRUE.equals(request.getSmsChannelEnabled())) {
            verifyEntitlement(tenantId, ENTITLEMENT_SMS, "SMS notifications");
        }
        if (Boolean.TRUE.equals(request.getWebhookChannelEnabled())) {
            verifyEntitlement(tenantId, ENTITLEMENT_WEBHOOK, "Webhook notifications");
        }

        NotificationTenantConfigurationEntity entity = configRepository.findByTenantId(tenantId)
                .orElse(null);

        String previousStateJson = null;
        if (entity != null) {
            // Optimistic locking revision verification
            if (request.getExpectedRevision() != null && !request.getExpectedRevision().equals(entity.getRevision())) {
                throw new OptimisticLockingFailureException("Optimistic lock conflict: configuration was modified concurrently. Expected revision: "
                        + request.getExpectedRevision() + ", current revision: " + entity.getRevision());
            }
            try {
                previousStateJson = objectMapper.writeValueAsString(toDto(entity));
            } catch (Exception ex) {
                log.warn("Failed to serialize previous state for tenant {}: {}", tenantId, ex.getMessage());
            }
        } else {
            entity = NotificationTenantConfigurationEntity.builder()
                    .tenantId(tenantId)
                    .revision(1L)
                    .schemaVersion("1.0")
                    .createdAt(LocalDateTime.now())
                    .build();
        }

        // Apply overrides
        if (request.getDefaultLocale() != null) entity.setDefaultLocale(request.getDefaultLocale().trim().toLowerCase());
        if (request.getReminderLeadTimeMinutes() != null) entity.setReminderLeadTimeMinutes(request.getReminderLeadTimeMinutes());
        if (request.getSenderDisplayName() != null) entity.setSenderDisplayName(request.getSenderDisplayName().trim());
        if (request.getReplyToEmail() != null) entity.setReplyToEmail(request.getReplyToEmail().trim());
        if (request.getLogoUrl() != null) entity.setLogoUrl(request.getLogoUrl().trim());
        if (request.getPrimaryBrandColorHex() != null) entity.setPrimaryBrandColorHex(request.getPrimaryBrandColorHex().trim());
        if (request.getEmailChannelEnabled() != null) entity.setEmailChannelEnabled(request.getEmailChannelEnabled());
        if (request.getInAppChannelEnabled() != null) entity.setInAppChannelEnabled(request.getInAppChannelEnabled());
        if (request.getSmsChannelEnabled() != null) entity.setSmsChannelEnabled(request.getSmsChannelEnabled());
        if (request.getWebhookChannelEnabled() != null) entity.setWebhookChannelEnabled(request.getWebhookChannelEnabled());
        if (request.getQuietHoursEnabled() != null) entity.setQuietHoursEnabled(request.getQuietHoursEnabled());
        if (request.getQuietHoursStart() != null) entity.setQuietHoursStart(request.getQuietHoursStart().trim());
        if (request.getQuietHoursEnd() != null) entity.setQuietHoursEnd(request.getQuietHoursEnd().trim());
        if (request.getTimezone() != null) entity.setTimezone(request.getTimezone().trim());
        if (request.getDigestFrequency() != null) entity.setDigestFrequency(request.getDigestFrequency().trim().toUpperCase());
        if (request.getPermittedCategories() != null) entity.setPermittedCategories(request.getPermittedCategories().trim());

        entity.setUpdatedBy(actor != null ? actor : "SYSTEM");
        entity.setChangeReason(reason);
        entity.setUpdatedAt(LocalDateTime.now());

        NotificationTenantConfigurationEntity saved = configRepository.save(entity);

        // Record audit
        String newStateJson = null;
        try {
            newStateJson = objectMapper.writeValueAsString(toDto(saved));
        } catch (Exception ex) {
            log.warn("Failed to serialize new state for audit on tenant {}: {}", tenantId, ex.getMessage());
        }

        NotificationTenantConfigurationAuditEntity audit = NotificationTenantConfigurationAuditEntity.builder()
                .tenantId(tenantId)
                .action(previousStateJson == null ? "CREATE" : "UPDATE")
                .actor(actor != null ? actor : "SYSTEM")
                .previousStateJson(previousStateJson)
                .newStateJson(newStateJson)
                .reason(reason)
                .revision(saved.getRevision())
                .correlationId(correlationId)
                .timestamp(LocalDateTime.now())
                .build();
        auditRepository.save(audit);

        // Evict cache
        cacheService.evictTenantConfiguration(tenantId);
        log.info("Updated notification configuration for tenant {} to revision {} by {}",
                tenantId, saved.getRevision(), actor);

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TenantConfigurationPreviewResponse previewConfiguration(Long tenantId, UpdateTenantConfigurationRequest request) {
        if (tenantId == null) {
            throw new BadRequestException("tenantId cannot be null");
        }
        catalog.validate(request);

        EffectiveTenantConfigurationDto current = resolveEffectiveConfiguration(tenantId);

        // Construct mock entity reflecting current overrides + requested modifications
        Optional<NotificationTenantConfigurationEntity> existingOpt = configRepository.findByTenantId(tenantId);
        NotificationTenantConfigurationEntity previewEntity = existingOpt.map(e -> NotificationTenantConfigurationEntity.builder()
                .tenantId(tenantId)
                .revision(e.getRevision())
                .schemaVersion(e.getSchemaVersion())
                .defaultLocale(e.getDefaultLocale())
                .reminderLeadTimeMinutes(e.getReminderLeadTimeMinutes())
                .senderDisplayName(e.getSenderDisplayName())
                .replyToEmail(e.getReplyToEmail())
                .logoUrl(e.getLogoUrl())
                .primaryBrandColorHex(e.getPrimaryBrandColorHex())
                .emailChannelEnabled(e.getEmailChannelEnabled())
                .inAppChannelEnabled(e.getInAppChannelEnabled())
                .smsChannelEnabled(e.getSmsChannelEnabled())
                .webhookChannelEnabled(e.getWebhookChannelEnabled())
                .quietHoursEnabled(e.getQuietHoursEnabled())
                .quietHoursStart(e.getQuietHoursStart())
                .quietHoursEnd(e.getQuietHoursEnd())
                .timezone(e.getTimezone())
                .digestFrequency(e.getDigestFrequency())
                .permittedCategories(e.getPermittedCategories())
                .build()).orElse(NotificationTenantConfigurationEntity.builder().tenantId(tenantId).build());

        List<String> modified = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (request.getDefaultLocale() != null) { previewEntity.setDefaultLocale(request.getDefaultLocale()); modified.add("defaultLocale"); }
        if (request.getReminderLeadTimeMinutes() != null) { previewEntity.setReminderLeadTimeMinutes(request.getReminderLeadTimeMinutes()); modified.add("reminderLeadTimeMinutes"); }
        if (request.getSenderDisplayName() != null) { previewEntity.setSenderDisplayName(request.getSenderDisplayName()); modified.add("senderDisplayName"); }
        if (request.getReplyToEmail() != null) { previewEntity.setReplyToEmail(request.getReplyToEmail()); modified.add("replyToEmail"); }
        if (request.getLogoUrl() != null) { previewEntity.setLogoUrl(request.getLogoUrl()); modified.add("logoUrl"); }
        if (request.getPrimaryBrandColorHex() != null) { previewEntity.setPrimaryBrandColorHex(request.getPrimaryBrandColorHex()); modified.add("primaryBrandColorHex"); }
        if (request.getEmailChannelEnabled() != null) { previewEntity.setEmailChannelEnabled(request.getEmailChannelEnabled()); modified.add("emailChannelEnabled"); }
        if (request.getInAppChannelEnabled() != null) { previewEntity.setInAppChannelEnabled(request.getInAppChannelEnabled()); modified.add("inAppChannelEnabled"); }
        if (request.getSmsChannelEnabled() != null) {
            previewEntity.setSmsChannelEnabled(request.getSmsChannelEnabled());
            modified.add("smsChannelEnabled");
            if (Boolean.TRUE.equals(request.getSmsChannelEnabled()) && !checkEntitlement(tenantId, ENTITLEMENT_SMS)) {
                warnings.add("Tenant currently lacks subscription entitlement for SMS notifications (" + ENTITLEMENT_SMS + ")");
            }
        }
        if (request.getWebhookChannelEnabled() != null) {
            previewEntity.setWebhookChannelEnabled(request.getWebhookChannelEnabled());
            modified.add("webhookChannelEnabled");
            if (Boolean.TRUE.equals(request.getWebhookChannelEnabled()) && !checkEntitlement(tenantId, ENTITLEMENT_WEBHOOK)) {
                warnings.add("Tenant currently lacks subscription entitlement for Webhook delivery (" + ENTITLEMENT_WEBHOOK + ")");
            }
        }
        if (request.getQuietHoursEnabled() != null) { previewEntity.setQuietHoursEnabled(request.getQuietHoursEnabled()); modified.add("quietHoursEnabled"); }
        if (request.getQuietHoursStart() != null) { previewEntity.setQuietHoursStart(request.getQuietHoursStart()); modified.add("quietHoursStart"); }
        if (request.getQuietHoursEnd() != null) { previewEntity.setQuietHoursEnd(request.getQuietHoursEnd()); modified.add("quietHoursEnd"); }
        if (request.getTimezone() != null) { previewEntity.setTimezone(request.getTimezone()); modified.add("timezone"); }
        if (request.getDigestFrequency() != null) { previewEntity.setDigestFrequency(request.getDigestFrequency()); modified.add("digestFrequency"); }
        if (request.getPermittedCategories() != null) { previewEntity.setPermittedCategories(request.getPermittedCategories()); modified.add("permittedCategories"); }

        EffectiveTenantConfigurationDto proposed = buildEffectiveConfiguration(tenantId, previewEntity);

        return TenantConfigurationPreviewResponse.builder()
                .tenantId(tenantId)
                .currentEffective(current)
                .proposedEffective(proposed)
                .modifiedSettings(modified)
                .warnings(warnings)
                .build();
    }

    @Override
    @Transactional
    public TenantConfigurationDto resetTenantConfiguration(
            Long tenantId,
            String settingName,
            String actor,
            String reason,
            String correlationId
    ) {
        if (tenantId == null) {
            throw new BadRequestException("tenantId cannot be null");
        }

        NotificationTenantConfigurationEntity entity = configRepository.findByTenantId(tenantId).orElse(null);
        if (entity == null) {
            // Nothing to reset, already at platform defaults
            return TenantConfigurationDto.builder()
                    .tenantId(tenantId)
                    .revision(1L)
                    .schemaVersion("1.0")
                    .build();
        }

        String previousStateJson = null;
        try {
            previousStateJson = objectMapper.writeValueAsString(toDto(entity));
        } catch (Exception ex) {
            log.warn("Failed to serialize previous state for reset on tenant {}: {}", tenantId, ex.getMessage());
        }

        if (StringUtils.hasText(settingName)) {
            // Granular reset of a single setting
            resetSingleField(entity, settingName.trim());
            entity.setUpdatedBy(actor != null ? actor : "SYSTEM");
            entity.setChangeReason(reason != null ? reason : "Granular reset of " + settingName);
            entity.setUpdatedAt(LocalDateTime.now());
            NotificationTenantConfigurationEntity saved = configRepository.save(entity);

            recordAudit(tenantId, "RESET", actor, previousStateJson, toDto(saved), reason, saved.getRevision(), correlationId);
            cacheService.evictTenantConfiguration(tenantId);
            return toDto(saved);
        } else {
            // Full reset to platform defaults
            configRepository.delete(entity);
            recordAudit(tenantId, "RESET", actor, previousStateJson, null, reason, entity.getRevision() + 1, correlationId);
            cacheService.evictTenantConfiguration(tenantId);
            return TenantConfigurationDto.builder()
                    .tenantId(tenantId)
                    .revision(entity.getRevision() + 1)
                    .schemaVersion("1.0")
                    .build();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<TenantConfigurationAuditDto> getAuditHistory(Long tenantId) {
        if (tenantId == null) {
            throw new BadRequestException("tenantId cannot be null");
        }
        return auditRepository.findByTenantIdOrderByTimestampDesc(tenantId).stream()
                .map(this::toAuditDto)
                .collect(Collectors.toList());
    }

    // =========================================================================
    // Internal Precedence & Effective Configuration Builder
    // =========================================================================

    private EffectiveTenantConfigurationDto buildEffectiveConfiguration(Long tenantId, NotificationTenantConfigurationEntity entity) {
        Map<String, EffectiveSettingValue> explanation = new LinkedHashMap<>();
        LocalDateTime now = LocalDateTime.now();

        // 1. Locale
        String defaultLocale = TenantCustomizationCatalog.PLATFORM_DEFAULT_LOCALE;
        EffectiveSettingSource localeSource = EffectiveSettingSource.PLATFORM_DEFAULT;
        if (entity != null && entity.getDefaultLocale() != null) {
            defaultLocale = entity.getDefaultLocale();
            localeSource = EffectiveSettingSource.TENANT_OVERRIDE;
        }
        explanation.put("defaultLocale", EffectiveSettingValue.builder()
                .value(defaultLocale)
                .source(localeSource)
                .overridden(localeSource == EffectiveSettingSource.TENANT_OVERRIDE)
                .explanation(localeSource == EffectiveSettingSource.TENANT_OVERRIDE ? "Tenant customized default locale" : "Platform standard default locale")
                .build());

        // 2. Reminder Lead Time
        int reminderLeadTime = TenantCustomizationCatalog.PLATFORM_DEFAULT_REMINDER_LEAD_TIME_MINUTES;
        EffectiveSettingSource reminderSource = EffectiveSettingSource.PLATFORM_DEFAULT;
        if (entity != null && entity.getReminderLeadTimeMinutes() != null) {
            reminderLeadTime = entity.getReminderLeadTimeMinutes();
            reminderSource = EffectiveSettingSource.TENANT_OVERRIDE;
        }
        explanation.put("reminderLeadTimeMinutes", EffectiveSettingValue.builder()
                .value(reminderLeadTime)
                .source(reminderSource)
                .overridden(reminderSource == EffectiveSettingSource.TENANT_OVERRIDE)
                .explanation(reminderSource == EffectiveSettingSource.TENANT_OVERRIDE ? "Tenant customized reminder interval" : "Platform default 15m lead time")
                .build());

        // 3. Sender Display Name
        String senderName = TenantCustomizationCatalog.PLATFORM_DEFAULT_SENDER_NAME;
        EffectiveSettingSource senderSource = EffectiveSettingSource.PLATFORM_DEFAULT;
        if (entity != null && entity.getSenderDisplayName() != null) {
            senderName = entity.getSenderDisplayName();
            senderSource = EffectiveSettingSource.TENANT_OVERRIDE;
        }
        explanation.put("senderDisplayName", EffectiveSettingValue.builder()
                .value(senderName)
                .source(senderSource)
                .overridden(senderSource == EffectiveSettingSource.TENANT_OVERRIDE)
                .explanation(senderSource == EffectiveSettingSource.TENANT_OVERRIDE ? "Tenant branded sender display name" : "Platform standard sender name")
                .build());

        // 4. Reply-To Email
        String replyTo = entity != null ? entity.getReplyToEmail() : null;
        explanation.put("replyToEmail", EffectiveSettingValue.builder()
                .value(replyTo)
                .source(replyTo != null ? EffectiveSettingSource.TENANT_OVERRIDE : EffectiveSettingSource.PLATFORM_DEFAULT)
                .overridden(replyTo != null)
                .explanation(replyTo != null ? "Tenant custom reply-to inbox" : "No custom reply-to; platform handles replies")
                .build());

        // 5. Logo URL
        String logoUrl = entity != null ? entity.getLogoUrl() : null;
        explanation.put("logoUrl", EffectiveSettingValue.builder()
                .value(logoUrl)
                .source(logoUrl != null ? EffectiveSettingSource.TENANT_OVERRIDE : EffectiveSettingSource.PLATFORM_DEFAULT)
                .overridden(logoUrl != null)
                .explanation(logoUrl != null ? "Tenant customized logo reference" : "Platform default header branding")
                .build());

        // 6. Primary Brand Color Hex
        String brandColor = TenantCustomizationCatalog.PLATFORM_DEFAULT_PRIMARY_COLOR;
        EffectiveSettingSource colorSource = EffectiveSettingSource.PLATFORM_DEFAULT;
        if (entity != null && entity.getPrimaryBrandColorHex() != null) {
            brandColor = entity.getPrimaryBrandColorHex();
            colorSource = EffectiveSettingSource.TENANT_OVERRIDE;
        }
        explanation.put("primaryBrandColorHex", EffectiveSettingValue.builder()
                .value(brandColor)
                .source(colorSource)
                .overridden(colorSource == EffectiveSettingSource.TENANT_OVERRIDE)
                .explanation(colorSource == EffectiveSettingSource.TENANT_OVERRIDE ? "Tenant customized primary brand color" : "Platform default blue (#1D4ED8)")
                .build());

        // 7. Email Channel
        boolean emailEnabled = TenantCustomizationCatalog.PLATFORM_DEFAULT_EMAIL_ENABLED;
        EffectiveSettingSource emailSource = EffectiveSettingSource.PLATFORM_DEFAULT;
        if (entity != null && entity.getEmailChannelEnabled() != null) {
            emailEnabled = entity.getEmailChannelEnabled();
            emailSource = EffectiveSettingSource.TENANT_OVERRIDE;
        }
        // Tier 2: Check global emergency kill switch
        if (isEmergencyKillSwitchActive("notification.channel.email.enabled", tenantId)) {
            emailEnabled = false;
            emailSource = EffectiveSettingSource.MANDATORY_EMERGENCY_KILL_SWITCH;
        }
        explanation.put("emailChannelEnabled", EffectiveSettingValue.builder()
                .value(emailEnabled)
                .source(emailSource)
                .overridden(emailSource != EffectiveSettingSource.PLATFORM_DEFAULT)
                .explanation(emailSource == EffectiveSettingSource.MANDATORY_EMERGENCY_KILL_SWITCH ? "Disabled by platform operational emergency kill switch" : "Resolved email channel default")
                .build());

        // 8. In-App Channel
        boolean inAppEnabled = TenantCustomizationCatalog.PLATFORM_DEFAULT_IN_APP_ENABLED;
        EffectiveSettingSource inAppSource = EffectiveSettingSource.PLATFORM_DEFAULT;
        if (entity != null && entity.getInAppChannelEnabled() != null) {
            inAppEnabled = entity.getInAppChannelEnabled();
            inAppSource = EffectiveSettingSource.TENANT_OVERRIDE;
        }
        if (isEmergencyKillSwitchActive("notification.channel.in_app.enabled", tenantId)) {
            inAppEnabled = false;
            inAppSource = EffectiveSettingSource.MANDATORY_EMERGENCY_KILL_SWITCH;
        }
        explanation.put("inAppChannelEnabled", EffectiveSettingValue.builder()
                .value(inAppEnabled)
                .source(inAppSource)
                .overridden(inAppSource != EffectiveSettingSource.PLATFORM_DEFAULT)
                .explanation(inAppSource == EffectiveSettingSource.MANDATORY_EMERGENCY_KILL_SWITCH ? "Disabled by platform operational emergency kill switch" : "Resolved in-app channel default")
                .build());

        // 9. SMS Channel (Restricted)
        boolean smsEnabled = TenantCustomizationCatalog.PLATFORM_DEFAULT_SMS_ENABLED;
        EffectiveSettingSource smsSource = EffectiveSettingSource.PLATFORM_DEFAULT;
        if (entity != null && entity.getSmsChannelEnabled() != null) {
            smsEnabled = entity.getSmsChannelEnabled();
            smsSource = EffectiveSettingSource.TENANT_OVERRIDE;
        }
        if (smsEnabled && !checkEntitlement(tenantId, ENTITLEMENT_SMS)) {
            smsEnabled = false;
            smsSource = EffectiveSettingSource.SUBSCRIPTION_ENTITLEMENT_DENIED;
        }
        explanation.put("smsChannelEnabled", EffectiveSettingValue.builder()
                .value(smsEnabled)
                .source(smsSource)
                .overridden(smsSource != EffectiveSettingSource.PLATFORM_DEFAULT)
                .explanation(smsSource == EffectiveSettingSource.SUBSCRIPTION_ENTITLEMENT_DENIED ? "Denied: subscription tier lacks SMS entitlement" : "Resolved SMS channel default")
                .build());

        // 10. Webhook Channel (Restricted)
        boolean webhookEnabled = TenantCustomizationCatalog.PLATFORM_DEFAULT_WEBHOOK_ENABLED;
        EffectiveSettingSource webhookSource = EffectiveSettingSource.PLATFORM_DEFAULT;
        if (entity != null && entity.getWebhookChannelEnabled() != null) {
            webhookEnabled = entity.getWebhookChannelEnabled();
            webhookSource = EffectiveSettingSource.TENANT_OVERRIDE;
        }
        if (webhookEnabled && !checkEntitlement(tenantId, ENTITLEMENT_WEBHOOK)) {
            webhookEnabled = false;
            webhookSource = EffectiveSettingSource.SUBSCRIPTION_ENTITLEMENT_DENIED;
        }
        if (isEmergencyKillSwitchActive("notification.channel.webhook.enabled", tenantId)) {
            webhookEnabled = false;
            webhookSource = EffectiveSettingSource.MANDATORY_EMERGENCY_KILL_SWITCH;
        }
        explanation.put("webhookChannelEnabled", EffectiveSettingValue.builder()
                .value(webhookEnabled)
                .source(webhookSource)
                .overridden(webhookSource != EffectiveSettingSource.PLATFORM_DEFAULT)
                .explanation(webhookSource == EffectiveSettingSource.MANDATORY_EMERGENCY_KILL_SWITCH ? "Disabled by platform operational emergency kill switch" :
                        (webhookSource == EffectiveSettingSource.SUBSCRIPTION_ENTITLEMENT_DENIED ? "Denied: subscription tier lacks Webhook entitlement" : "Resolved webhook channel default"))
                .build());

        // 11. Quiet Hours
        boolean quietHoursEnabled = TenantCustomizationCatalog.PLATFORM_DEFAULT_QUIET_HOURS_ENABLED;
        String quietStart = TenantCustomizationCatalog.PLATFORM_DEFAULT_QUIET_HOURS_START;
        String quietEnd = TenantCustomizationCatalog.PLATFORM_DEFAULT_QUIET_HOURS_END;
        EffectiveSettingSource quietSource = EffectiveSettingSource.PLATFORM_DEFAULT;
        if (entity != null && entity.getQuietHoursEnabled() != null) {
            quietHoursEnabled = entity.getQuietHoursEnabled();
            quietSource = EffectiveSettingSource.TENANT_OVERRIDE;
        }
        if (entity != null && entity.getQuietHoursStart() != null) quietStart = entity.getQuietHoursStart();
        if (entity != null && entity.getQuietHoursEnd() != null) quietEnd = entity.getQuietHoursEnd();
        explanation.put("quietHoursEnabled", EffectiveSettingValue.builder()
                .value(quietHoursEnabled)
                .source(quietSource)
                .overridden(quietSource == EffectiveSettingSource.TENANT_OVERRIDE)
                .explanation(quietSource == EffectiveSettingSource.TENANT_OVERRIDE ? "Tenant customized quiet hours policy" : "Platform default quiet hours (disabled)")
                .build());

        // 12. Timezone & Digest
        String timezone = (entity != null && entity.getTimezone() != null) ? entity.getTimezone() : TenantCustomizationCatalog.PLATFORM_DEFAULT_TIMEZONE;
        String digestFrequency = (entity != null && entity.getDigestFrequency() != null) ? entity.getDigestFrequency() : TenantCustomizationCatalog.PLATFORM_DEFAULT_DIGEST_FREQUENCY;
        String permittedCategories = (entity != null && entity.getPermittedCategories() != null) ? entity.getPermittedCategories() : TenantCustomizationCatalog.PLATFORM_DEFAULT_PERMITTED_CATEGORIES;

        return EffectiveTenantConfigurationDto.builder()
                .tenantId(tenantId)
                .revision(entity != null ? entity.getRevision() : 1L)
                .schemaVersion(entity != null ? entity.getSchemaVersion() : "1.0")
                .defaultLocale(defaultLocale)
                .reminderLeadTimeMinutes(reminderLeadTime)
                .senderDisplayName(senderName)
                .replyToEmail(replyTo)
                .logoUrl(logoUrl)
                .primaryBrandColorHex(brandColor)
                .emailChannelEnabled(emailEnabled)
                .inAppChannelEnabled(inAppEnabled)
                .smsChannelEnabled(smsEnabled)
                .webhookChannelEnabled(webhookEnabled)
                .quietHoursEnabled(quietHoursEnabled)
                .quietHoursStart(quietStart)
                .quietHoursEnd(quietEnd)
                .timezone(timezone)
                .digestFrequency(digestFrequency)
                .permittedCategories(permittedCategories)
                .evaluatedAt(now)
                .settingsExplanation(explanation)
                .build();
    }

    private EffectiveTenantConfigurationDto buildDefaultEffectiveConfiguration(Long tenantId) {
        return buildEffectiveConfiguration(tenantId, null);
    }

    private boolean isEmergencyKillSwitchActive(String flagKey, Long tenantId) {
        if (featureFlagServiceProvider != null) {
            NotificationFeatureFlagService flagService = featureFlagServiceProvider.getIfAvailable();
            if (flagService != null) {
                FeatureFlagEvaluationResult eval = flagService.evaluate(flagKey, tenantId);
                return eval.getReason() != null && !eval.getReason().contains("FLAG_NOT_FOUND") && !eval.isEnabled();
            }
        }
        return false;
    }

    private boolean checkEntitlement(Long tenantId, String entitlementId) {
        if (tenantId == null || entitlementId == null) return false;
        if (entitlementClientProvider != null) {
            SubscriptionEntitlementClient client = entitlementClientProvider.getIfAvailable();
            if (client != null) {
                try {
                    Optional<CompanyEntitlementDto> dtoOpt = client.resolveCompanyEntitlements(tenantId);
                    return dtoOpt.map(dto -> dto.isFeatureEntitled(entitlementId)).orElse(false);
                } catch (Exception ex) {
                    log.warn("Entitlement resolution check failed for tenant {} on {}: {}", tenantId, entitlementId, ex.getMessage());
                    return false;
                }
            }
        }
        return false;
    }

    private void verifyEntitlement(Long tenantId, String entitlementId, String featureName) {
        if (!checkEntitlement(tenantId, entitlementId)) {
            throw new BadRequestException("Tenant " + tenantId + " lacks active subscription entitlement for "
                    + featureName + " (" + entitlementId + ")");
        }
    }

    private void resetSingleField(NotificationTenantConfigurationEntity entity, String settingName) {
        switch (settingName) {
            case "defaultLocale" -> entity.setDefaultLocale(null);
            case "reminderLeadTimeMinutes" -> entity.setReminderLeadTimeMinutes(null);
            case "senderDisplayName" -> entity.setSenderDisplayName(null);
            case "replyToEmail" -> entity.setReplyToEmail(null);
            case "logoUrl" -> entity.setLogoUrl(null);
            case "primaryBrandColorHex" -> entity.setPrimaryBrandColorHex(null);
            case "emailChannelEnabled" -> entity.setEmailChannelEnabled(null);
            case "inAppChannelEnabled" -> entity.setInAppChannelEnabled(null);
            case "smsChannelEnabled" -> entity.setSmsChannelEnabled(null);
            case "webhookChannelEnabled" -> entity.setWebhookChannelEnabled(null);
            case "quietHoursEnabled" -> entity.setQuietHoursEnabled(null);
            case "quietHoursStart" -> entity.setQuietHoursStart(null);
            case "quietHoursEnd" -> entity.setQuietHoursEnd(null);
            case "timezone" -> entity.setTimezone(null);
            case "digestFrequency" -> entity.setDigestFrequency(null);
            case "permittedCategories" -> entity.setPermittedCategories(null);
            default -> throw new BadRequestException("Unknown setting name for reset: " + settingName);
        }
    }

    private void recordAudit(
            Long tenantId,
            String action,
            String actor,
            String previousStateJson,
            TenantConfigurationDto newState,
            String reason,
            Long revision,
            String correlationId
    ) {
        String newStateJson = null;
        if (newState != null) {
            try {
                newStateJson = objectMapper.writeValueAsString(newState);
            } catch (Exception ignored) {}
        }
        NotificationTenantConfigurationAuditEntity audit = NotificationTenantConfigurationAuditEntity.builder()
                .tenantId(tenantId)
                .action(action)
                .actor(actor != null ? actor : "SYSTEM")
                .previousStateJson(previousStateJson)
                .newStateJson(newStateJson)
                .reason(reason)
                .revision(revision)
                .correlationId(correlationId)
                .timestamp(LocalDateTime.now())
                .build();
        auditRepository.save(audit);
    }

    private TenantConfigurationDto toDto(NotificationTenantConfigurationEntity entity) {
        if (entity == null) return null;
        return TenantConfigurationDto.builder()
                .id(entity.getId())
                .tenantId(entity.getTenantId())
                .revision(entity.getRevision())
                .schemaVersion(entity.getSchemaVersion())
                .defaultLocale(entity.getDefaultLocale())
                .reminderLeadTimeMinutes(entity.getReminderLeadTimeMinutes())
                .senderDisplayName(entity.getSenderDisplayName())
                .replyToEmail(entity.getReplyToEmail())
                .logoUrl(entity.getLogoUrl())
                .primaryBrandColorHex(entity.getPrimaryBrandColorHex())
                .emailChannelEnabled(entity.getEmailChannelEnabled())
                .inAppChannelEnabled(entity.getInAppChannelEnabled())
                .smsChannelEnabled(entity.getSmsChannelEnabled())
                .webhookChannelEnabled(entity.getWebhookChannelEnabled())
                .quietHoursEnabled(entity.getQuietHoursEnabled())
                .quietHoursStart(entity.getQuietHoursStart())
                .quietHoursEnd(entity.getQuietHoursEnd())
                .timezone(entity.getTimezone())
                .digestFrequency(entity.getDigestFrequency())
                .permittedCategories(entity.getPermittedCategories())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .updatedBy(entity.getUpdatedBy())
                .changeReason(entity.getChangeReason())
                .build();
    }

    private TenantConfigurationAuditDto toAuditDto(NotificationTenantConfigurationAuditEntity audit) {
        return TenantConfigurationAuditDto.builder()
                .id(audit.getId())
                .tenantId(audit.getTenantId())
                .action(audit.getAction())
                .actor(audit.getActor())
                .previousStateJson(audit.getPreviousStateJson())
                .newStateJson(audit.getNewStateJson())
                .reason(audit.getReason())
                .revision(audit.getRevision())
                .correlationId(audit.getCorrelationId())
                .timestamp(audit.getTimestamp())
                .build();
    }
}
