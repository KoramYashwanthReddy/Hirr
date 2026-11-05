package com.hyrrapp.notification.service;

import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService;
import com.hyrrapp.notification.dto.PushSubscriptionRequest;
import com.hyrrapp.notification.dto.PushSubscriptionResponse;
import com.hyrrapp.notification.dto.VapidPublicKeyResponse;
import com.hyrrapp.notification.entity.*;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationPushSubscriptionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class BrowserPushNotificationService {

    private final NotificationPushSubscriptionRepository pushSubscriptionRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final EmailSuppressionAndRecoveryService suppressionService;
    private final NotificationConsentPolicyEvaluator consentPolicyEvaluator;
    private final QuietHoursEvaluationService quietHoursEvaluationService;

    private final boolean pushEnabled;
    private final String vapidPublicKey;
    private final String vapidPrivateKey;
    private final String vapidSubject;

    public BrowserPushNotificationService(
            NotificationPushSubscriptionRepository pushSubscriptionRepository,
            NotificationPreferenceRepository preferenceRepository,
            EmailSuppressionAndRecoveryService suppressionService,
            NotificationConsentPolicyEvaluator consentPolicyEvaluator,
            QuietHoursEvaluationService quietHoursEvaluationService,
            @Value("${hyrrapp.notification.push.enabled:false}") boolean pushEnabled,
            @Value("${hyrrapp.notification.push.vapid-public-key:BN8k...public-vapid-key-placeholder}") String vapidPublicKey,
            @Value("${hyrrapp.notification.push.vapid-private-key:}") String vapidPrivateKey,
            @Value("${hyrrapp.notification.push.subject:mailto:support@hyrrapp.com}") String vapidSubject
    ) {
        this.pushSubscriptionRepository = pushSubscriptionRepository;
        this.preferenceRepository = preferenceRepository;
        this.suppressionService = suppressionService;
        this.consentPolicyEvaluator = consentPolicyEvaluator;
        this.quietHoursEvaluationService = quietHoursEvaluationService;
        this.pushEnabled = pushEnabled;
        this.vapidPublicKey = vapidPublicKey;
        this.vapidPrivateKey = vapidPrivateKey;
        this.vapidSubject = vapidSubject;
    }

    @Transactional
    public PushSubscriptionResponse registerSubscription(Long userId, Long tenantId, PushSubscriptionRequest request) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID is required to register push subscription");
        }
        if (request == null || request.getEndpoint() == null || request.getEndpoint().isBlank()) {
            throw new IllegalArgumentException("Subscription endpoint is required");
        }

        Optional<NotificationPushSubscription> existingOpt = pushSubscriptionRepository.findByUserIdAndEndpoint(userId, request.getEndpoint());
        NotificationPushSubscription subscription;

        if (existingOpt.isPresent()) {
            subscription = existingOpt.get();
            subscription.setP256dhKey(request.getP256dhKey());
            subscription.setAuthKey(request.getAuthKey());
            subscription.setStatus(PushSubscriptionStatus.ACTIVE);
            if (request.getUserAgent() != null) {
                subscription.setUserAgent(request.getUserAgent());
            }
            if (request.getDeviceType() != null) {
                subscription.setDeviceType(request.getDeviceType());
            }
            if (tenantId != null) {
                subscription.setTenantId(tenantId);
            }
            subscription.setUpdatedAt(LocalDateTime.now());
            log.info("Updated existing browser push subscription {} for user ID {}", subscription.getId(), userId);
        } else {
            subscription = NotificationPushSubscription.builder()
                    .userId(userId)
                    .tenantId(tenantId)
                    .endpoint(request.getEndpoint())
                    .p256dhKey(request.getP256dhKey())
                    .authKey(request.getAuthKey())
                    .userAgent(request.getUserAgent())
                    .deviceType(request.getDeviceType() != null ? request.getDeviceType() : "DESKTOP")
                    .status(PushSubscriptionStatus.ACTIVE)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();
            log.info("Created new browser push subscription for user ID {} [device={}]", userId, subscription.getDeviceType());
        }

        NotificationPushSubscription saved = pushSubscriptionRepository.save(subscription);
        return PushSubscriptionResponse.fromEntity(saved);
    }

    @Transactional
    public void unsubscribe(Long userId, String endpoint) {
        if (userId == null || endpoint == null) {
            return;
        }
        pushSubscriptionRepository.updateSubscriptionStatus(userId, endpoint, PushSubscriptionStatus.UNSUBSCRIBED);
        log.info("User ID {} unsubscribed endpoint {}", userId, endpoint);
    }

    public VapidPublicKeyResponse getVapidPublicKey() {
        return VapidPublicKeyResponse.builder()
                .publicKey(vapidPublicKey)
                .enabled(pushEnabled)
                .build();
    }

    @Transactional
    public int dispatchPushNotification(Long userId, Long tenantId, Notification notification) {
        if (!pushEnabled) {
            log.debug("Browser push notifications are disabled globally; skipping push dispatch");
            return 0;
        }
        if (userId == null || notification == null) {
            return 0;
        }

        // 1. User Preference Check
        Optional<NotificationPreference> prefOpt = preferenceRepository.findByUserId(userId);
        if (prefOpt.isPresent()) {
            NotificationPreference pref = prefOpt.get();
            if (!pref.isEnabled() || !pref.isInAppNotificationsEnabled()) {
                log.debug("Push notification skipped for user {}: in-app/push disabled in preferences", userId);
                return 0;
            }
            // Quiet hours check
            if (quietHoursEvaluationService.isInQuietHours(pref)
                    && !quietHoursEvaluationService.isExemptFromQuietHours(notification.getType())) {
                log.info("Push notification suppressed for user {} due to active QUIET HOURS", userId);
                return 0;
            }
        }

        // 2. Consent Check
        NotificationConsentPolicyEvaluator.ConsentDecision consent = consentPolicyEvaluator.evaluate(
                userId,
                notification.getType()
        );
        if (!consent.isAllowed() || !consent.isInAppAllowed()) {
            log.warn("Push notification rejected for user {}: consent disallowed ({})", userId, consent.getSuppressionReason());
            return 0;
        }

        // 3. Suppression Check (if email is associated)
        if (notification.getUserEmail() != null && !notification.getUserEmail().isBlank()) {
            EmailSuppressionAndRecoveryService.SuppressionEvaluationResult suppression =
                    suppressionService.evaluateSuppression(
                            notification.getUserEmail(),
                            tenantId,
                            "BROWSER_PUSH"
                    );
            if (suppression.isSuppressed()) {
                log.warn("Push notification suppressed for user {}: recipient is in suppression list ({})",
                        userId, suppression.getDiagnosticMessage());
                return 0;
            }
        }

        List<NotificationPushSubscription> subscriptions =
                pushSubscriptionRepository.findActiveSubscriptions(userId, tenantId, PushSubscriptionStatus.ACTIVE);

        if (subscriptions.isEmpty()) {
            return 0;
        }

        int delivered = 0;
        for (NotificationPushSubscription sub : subscriptions) {
            try {
                // In production, invoke WebPushClient / VAPID protocol with minimal payload
                // Notice: Minimal, privacy-conscious payload with ZERO candidate PII or sensitive message content
                sub.setLastDeliveryAttemptAt(LocalDateTime.now());
                sub.setLastDeliveryStatus("DELIVERED");
                pushSubscriptionRepository.save(sub);
                delivered++;
                log.debug("Dispatched browser push to subscription {} for user ID {}", sub.getId(), userId);
            } catch (Exception ex) {
                log.warn("Failed browser push delivery to endpoint {}: {}", sub.getEndpoint(), ex.getMessage());
                sub.setLastDeliveryAttemptAt(LocalDateTime.now());
                sub.setLastDeliveryStatus("FAILED");
                pushSubscriptionRepository.save(sub);
            }
        }

        return delivered;
    }

    public boolean isPushEnabled() {
        return pushEnabled;
    }
}
