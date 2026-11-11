package com.hyrrapp.modules.referral.notification;

import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.referral.notification.catalog.ReferralNotificationCatalog;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Referral Notification Catalog Test")
class ReferralNotificationCatalogTest {

    @Test
    @DisplayName("Catalog contains all 11 referral and credit lifecycle notification definitions")
    void shouldContainAllCatalogEntries() {
        List<ReferralNotificationCatalog> entries = ReferralNotificationCatalog.getAllEntries();
        assertThat(entries).hasSize(11);

        assertThat(ReferralNotificationCatalog.findByNotificationType(NotificationType.REFERRAL_SUBMITTED))
                .isPresent()
                .hasValueSatisfying(item -> {
                    assertThat(item.getEmailType()).isEqualTo(EmailType.REFERRAL_SUBMITTED);
                    assertThat(item.getCategory()).isEqualTo("REFERRAL");
                    assertThat(item.getPrivacyTier()).isEqualTo("REFERRER_CONFIDENTIAL");
                    assertThat(item.isEmailPermitted()).isTrue();
                    assertThat(item.getDefaultTitle()).contains("Referral Submitted");
                });

        assertThat(ReferralNotificationCatalog.findByNotificationType(NotificationType.REFERRAL_CREDIT_AWARD_ISSUED))
                .isPresent()
                .hasValueSatisfying(item -> {
                    assertThat(item.getEmailType()).isEqualTo(EmailType.REFERRAL_CREDIT_AWARD_ISSUED);
                    assertThat(item.getCategory()).isEqualTo("CREDIT_REWARD");
                    assertThat(item.getPrivacyTier()).isEqualTo("PARTICIPANT_ONLY");
                    assertThat(item.isEmailPermitted()).isTrue();
                    assertThat(item.getDefaultTitle()).contains("Credits Awarded");
                });
    }

    @Test
    @DisplayName("Lookup by name returns matching enum value safely")
    void shouldFindByNameCaseInsensitively() {
        Optional<ReferralNotificationCatalog> found = ReferralNotificationCatalog.findByName("referral_qualified");
        assertThat(found).isPresent();
        assertThat(found.get().getNotificationType()).isEqualTo(NotificationType.REFERRAL_QUALIFIED);

        assertThat(ReferralNotificationCatalog.findByName("INVALID_NAME")).isEmpty();
        assertThat(ReferralNotificationCatalog.findByName(null)).isEmpty();
    }
}

