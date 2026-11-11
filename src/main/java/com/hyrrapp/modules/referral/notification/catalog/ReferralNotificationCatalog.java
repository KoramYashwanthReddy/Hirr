package com.hyrrapp.modules.referral.notification.catalog;

import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.notification.entity.NotificationType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Authoritative catalog defining all referral and credit lifecycle notifications,
 * their classification, delivery channels, privacy tiers, and message policies.
 */
@Getter
@RequiredArgsConstructor
public enum ReferralNotificationCatalog {

    REFERRAL_SUBMITTED(
            NotificationType.REFERRAL_SUBMITTED,
            EmailType.REFERRAL_SUBMITTED,
            "REFERRAL",
            "REFERRER_CONFIDENTIAL",
            true,
            "Referral Submitted Successfully",
            "Notifies the referrer that their candidate referral has been submitted and registered."),

    REFERRAL_QUALIFIED(
            NotificationType.REFERRAL_QUALIFIED,
            EmailType.REFERRAL_QUALIFIED,
            "REFERRAL",
            "REFERRER_CONFIDENTIAL",
            true,
            "Referral Candidate Qualified",
            "Notifies the referrer that their referred candidate has passed initial screening / resume qualification."),

    REFERRAL_COMPLETED(
            NotificationType.REFERRAL_COMPLETED,
            EmailType.REFERRAL_COMPLETED,
            "REFERRAL",
            "REFERRER_CONFIDENTIAL",
            true,
            "Referral Milestone Completed",
            "Notifies the referrer that their referred candidate has achieved a milestone (e.g. interview attended or hiring milestone)."),

    REFERRAL_CREDIT_AWARD_ISSUED(
            NotificationType.REFERRAL_CREDIT_AWARD_ISSUED,
            EmailType.REFERRAL_CREDIT_AWARD_ISSUED,
            "CREDIT_REWARD",
            "PARTICIPANT_ONLY",
            true,
            "New Referral Credits Awarded",
            "Notifies the recipient that pending Hirr Credits have been awarded for a referral milestone."),

    REFERRAL_CREDIT_AWARD_MATURED(
            NotificationType.REFERRAL_CREDIT_AWARD_MATURED,
            EmailType.REFERRAL_CREDIT_AWARD_MATURED,
            "CREDIT_REWARD",
            "PARTICIPANT_ONLY",
            true,
            "Referral Credits Matured & Available",
            "Notifies the wallet holder that pending referral credits have completed their hold period and are now spendable."),

    REFERRAL_CREDIT_AWARD_EXPIRED(
            NotificationType.REFERRAL_CREDIT_AWARD_EXPIRED,
            EmailType.REFERRAL_CREDIT_AWARD_EXPIRED,
            "CREDIT_REWARD",
            "PARTICIPANT_ONLY",
            true,
            "Referral Credits Expired",
            "Alerts the wallet holder that an unspent credit award has reached its expiration date."),

    REFERRAL_CREDIT_CONSUMED(
            NotificationType.REFERRAL_CREDIT_CONSUMED,
            EmailType.REFERRAL_CREDIT_CONSUMED,
            "CREDIT_REWARD",
            "PARTICIPANT_ONLY",
            true,
            "Hirr Credits Deducted",
            "Notifies the wallet holder that credits have been deducted/consumed for platform services or purchases."),

    REFERRAL_CREDIT_REFUNDED(
            NotificationType.REFERRAL_CREDIT_REFUNDED,
            EmailType.REFERRAL_CREDIT_REFUNDED,
            "CREDIT_REWARD",
            "PARTICIPANT_ONLY",
            true,
            "Hirr Credits Refunded",
            "Notifies the wallet holder that previously consumed credits have been refunded to their balance."),

    REFERRAL_CREDIT_REDEMPTION_SUCCEEDED(
            NotificationType.REFERRAL_CREDIT_REDEMPTION_SUCCEEDED,
            EmailType.REFERRAL_CREDIT_REDEMPTION_SUCCEEDED,
            "CREDIT_REWARD",
            "PARTICIPANT_ONLY",
            true,
            "Credit Redemption Succeeded",
            "Confirms that a requested credit payout or redemption has successfully completed."),

    REFERRAL_CREDIT_REDEMPTION_FAILED(
            NotificationType.REFERRAL_CREDIT_REDEMPTION_FAILED,
            EmailType.REFERRAL_CREDIT_REDEMPTION_FAILED,
            "CREDIT_REWARD",
            "PARTICIPANT_ONLY",
            true,
            "Credit Redemption Failed",
            "Alerts the user that their redemption attempt failed and credits remain restored in their wallet."),

    REFERRAL_DISPUTE_ADJUSTED(
            NotificationType.REFERRAL_DISPUTE_ADJUSTED,
            EmailType.REFERRAL_DISPUTE_ADJUSTED,
            "CREDIT_REWARD",
            "PARTICIPANT_ONLY",
            true,
            "Referral Dispute Resolution Adjustment",
            "Notifies the affected party of an administrative ledger adjustment resulting from dispute resolution.");

    private final NotificationType notificationType;
    private final EmailType emailType;
    private final String category;
    private final String privacyTier;
    private final boolean emailPermitted;
    private final String defaultTitle;
    private final String description;

    public static Optional<ReferralNotificationCatalog> findByNotificationType(NotificationType type) {
        if (type == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(item -> item.getNotificationType() == type)
                .findFirst();
    }

    public static Optional<ReferralNotificationCatalog> findByName(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(valueOf(name.trim().toUpperCase()));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public static List<ReferralNotificationCatalog> getAllEntries() {
        return List.of(values());
    }
}

