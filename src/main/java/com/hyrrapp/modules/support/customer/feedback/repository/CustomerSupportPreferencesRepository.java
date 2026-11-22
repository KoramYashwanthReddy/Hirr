package com.hyrrapp.modules.support.customer.feedback.repository;

import com.hyrrapp.modules.support.customer.feedback.entity.CustomerSupportPreferencesEntity;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerSupportPreferencesRepository extends JpaRepository<CustomerSupportPreferencesEntity, Long> {

    @Modifying
    @Query(value = """
            INSERT INTO customer_support_preferences
                (user_id, email_notifications_enabled, in_app_notifications_enabled,
                 feedback_invitations_enabled, preferred_channel, created_at, updated_at)
            VALUES
                (:userId, :emailEnabled, :inAppEnabled, :feedbackEnabled, :preferredChannel,
                 CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            ON CONFLICT (user_id) DO UPDATE SET
                email_notifications_enabled = EXCLUDED.email_notifications_enabled,
                in_app_notifications_enabled = EXCLUDED.in_app_notifications_enabled,
                feedback_invitations_enabled = EXCLUDED.feedback_invitations_enabled,
                preferred_channel = EXCLUDED.preferred_channel,
                updated_at = CURRENT_TIMESTAMP
            """, nativeQuery = true)
    void upsert(@Param("userId") Long userId,
                @Param("emailEnabled") boolean emailEnabled,
                @Param("inAppEnabled") boolean inAppEnabled,
                @Param("feedbackEnabled") boolean feedbackEnabled,
                @Param("preferredChannel") String preferredChannel);
}
