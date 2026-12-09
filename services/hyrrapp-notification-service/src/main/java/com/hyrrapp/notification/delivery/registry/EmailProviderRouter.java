package com.hyrrapp.notification.delivery.registry;

import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter.ProviderSubmissionCommand;
import com.hyrrapp.notification.delivery.capabilities.EmailProviderCapabilities;
import com.hyrrapp.notification.featureflag.FeatureFlagEvaluationResult;
import com.hyrrapp.notification.featureflag.NotificationFeatureFlagService;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Optional;

/**
 * Module 44: Provider Selection & Routing Engine.
 *
 * Enforces:
 * - Deterministic primary and failover provider selection.
 * - Provider capability matching against submission commands.
 * - Module 43 Feature Flag operational kill switch integration.
 * - Safe fallback to sandbox or available connectors when primary is degraded or disabled.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailProviderRouter {

    private final EmailProviderRegistry providerRegistry;
    private final NotificationEmailProperties emailProperties;
    private final ObjectProvider<NotificationFeatureFlagService> featureFlagServiceProvider;

    @Data
    @Builder
    public static class RoutingDecision {
        private EmailDeliveryProviderAdapter primaryAdapter;
        private EmailDeliveryProviderAdapter secondaryAdapter;
        private boolean eligible;
        private String rejectionReason;
    }

    /**
     * Resolves the primary provider adapter and eligible secondary failover adapter for an email command.
     */
    public RoutingDecision resolveProviders(ProviderSubmissionCommand command, Long tenantId) {
        // 1. Module 43 Operational Feature Flag Kill Switch on email channel
        if (featureFlagServiceProvider != null) {
            NotificationFeatureFlagService flagService = featureFlagServiceProvider.getIfAvailable();
            if (flagService != null) {
                FeatureFlagEvaluationResult channelEval = flagService.evaluate("notification.channel.email.enabled", tenantId);
                if (channelEval.getReason() != null && !channelEval.getReason().contains("FLAG_NOT_FOUND") && !channelEval.isEnabled()) {
                    log.warn("Email delivery channel disabled by operational feature flag [reason={}]", channelEval.getReason());
                    return RoutingDecision.builder()
                            .eligible(false)
                            .rejectionReason("Email delivery channel disabled by operational feature flag: " + channelEval.getReason())
                            .build();
                }
            }
        }

        String configuredPrimaryId = emailProperties.getProviderId();
        // A disabled SMTP transport still supports local capture. Use its dedicated
        // registry entry so its sandbox response and TLS checks are preserved.
        String effectivePrimaryId = !emailProperties.isEnabled() && "JAKARTA_SMTP".equalsIgnoreCase(configuredPrimaryId)
                ? "LOCAL_SANDBOX_CAPTURE" : configuredPrimaryId;
        EmailDeliveryProviderAdapter primary = resolveEligibleAdapter(effectivePrimaryId, command, tenantId);

        // If configured primary is not eligible, attempt to resolve secondary as primary fallback
        if (primary == null && StringUtils.hasText(emailProperties.getSecondaryProviderId())) {
            log.warn("Configured primary provider '{}' ineligible; checking secondary '{}' as fallback",
                    configuredPrimaryId, emailProperties.getSecondaryProviderId());
            primary = resolveEligibleAdapter(emailProperties.getSecondaryProviderId(), command, tenantId);
        }

        // If still no primary, fallback to MOCK_SANDBOX or LOCAL_SANDBOX_CAPTURE
        if (primary == null) {
            Optional<EmailDeliveryProviderAdapter> sandboxOpt = providerRegistry.getAdapter("MOCK_SANDBOX");
            if (sandboxOpt.isPresent()) {
                primary = sandboxOpt.get();
                log.info("Defaulted to MOCK_SANDBOX as fallback email provider");
            }
        }

        if (primary == null) {
            return RoutingDecision.builder()
                    .eligible(false)
                    .rejectionReason("No eligible email delivery provider registered or enabled for request")
                    .build();
        }

        // Resolve secondary provider for failover
        EmailDeliveryProviderAdapter secondary = null;
        if (emailProperties.isFailoverEnabled() && StringUtils.hasText(emailProperties.getSecondaryProviderId())) {
            String secondaryId = emailProperties.getSecondaryProviderId();
            if (!secondaryId.equalsIgnoreCase(primary.getProviderId())) {
                secondary = resolveEligibleAdapter(secondaryId, command, tenantId);
            }
        }

        return RoutingDecision.builder()
                .primaryAdapter(primary)
                .secondaryAdapter(secondary)
                .eligible(true)
                .build();
    }

    private EmailDeliveryProviderAdapter resolveEligibleAdapter(
            String providerId,
            ProviderSubmissionCommand command,
            Long tenantId) {

        if (!StringUtils.hasText(providerId)) {
            return null;
        }

        Optional<EmailDeliveryProviderAdapter> opt = providerRegistry.getAdapter(providerId);
        if (opt.isEmpty()) {
            log.warn("Requested email provider '{}' is not registered", providerId);
            return null;
        }

        EmailDeliveryProviderAdapter adapter = opt.get();

        // 1. Check registry enablement
        if (!providerRegistry.isProviderEnabled(providerId)) {
            log.warn("Email provider '{}' is administratively disabled in registry", providerId);
            return null;
        }

        // 2. Check Module 43 Provider-Specific Operational Feature Flag Kill Switch
        if (featureFlagServiceProvider != null) {
            NotificationFeatureFlagService flagService = featureFlagServiceProvider.getIfAvailable();
            if (flagService != null) {
                String providerFlagKey = "notification.email.provider." + providerId.toLowerCase() + ".enabled";
                FeatureFlagEvaluationResult providerEval = flagService.evaluate(providerFlagKey, tenantId);
                if (providerEval.getReason() != null && !providerEval.getReason().contains("FLAG_NOT_FOUND") && !providerEval.isEnabled()) {
                    log.warn("Email provider '{}' disabled by operational feature flag [flag={}, reason={}]",
                            providerId, providerFlagKey, providerEval.getReason());
                    return null;
                }
            }
        }

        // 3. Verify capabilities match command requirements
        EmailProviderCapabilities caps = adapter.getCapabilities();
        if (StringUtils.hasText(command.getHtmlBody()) && !caps.isHtmlSupported()) {
            log.warn("Provider '{}' does not support HTML emails", providerId);
            return null;
        }
        if (command.getSafeHeaders() != null && !command.getSafeHeaders().isEmpty() && !caps.isCustomHeadersSupported()) {
            log.warn("Provider '{}' does not support custom headers", providerId);
            return null;
        }

        return adapter;
    }
}
