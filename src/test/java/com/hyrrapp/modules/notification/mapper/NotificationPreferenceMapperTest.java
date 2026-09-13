package com.hyrrapp.modules.notification.mapper;

import com.hyrrapp.modules.notification.dto.NotificationPreferenceResponse;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationPreferenceMapperTest {

    @Test
    @DisplayName("NotificationPreferenceMapper: should map entity to NotificationPreferenceResponse")
    void testToResponse() {
        LocalDateTime now = LocalDateTime.now();
        NotificationPreference preference = NotificationPreference.builder()
                .id(1L)
                .enabled(true)
                .applicationNotificationsEnabled(true)
                .applicationStatusNotificationsEnabled(false)
                .interviewNotificationsEnabled(true)
                .interviewReminderNotificationsEnabled(false)
                .generalNotificationsEnabled(true)
                .createdAt(now)
                .updatedAt(now)
                .build();

        NotificationPreferenceResponse response = NotificationPreferenceMapper.toResponse(preference);

        assertThat(response).isNotNull();
        assertThat(response.isEnabled()).isTrue();
        assertThat(response.isApplicationNotificationsEnabled()).isTrue();
        assertThat(response.isApplicationStatusNotificationsEnabled()).isFalse();
        assertThat(response.isInterviewNotificationsEnabled()).isTrue();
        assertThat(response.isInterviewReminderNotificationsEnabled()).isFalse();
        assertThat(response.isGeneralNotificationsEnabled()).isTrue();
        assertThat(response.getCreatedAt()).isEqualTo(now);
        assertThat(response.getUpdatedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("NotificationPreferenceMapper: should return default all-enabled response when entity is null")
    void testToResponseNullEntity() {
        NotificationPreferenceResponse response = NotificationPreferenceMapper.toResponse(null);

        assertThat(response).isNotNull();
        assertThat(response.isEnabled()).isTrue();
        assertThat(response.isApplicationNotificationsEnabled()).isTrue();
        assertThat(response.isApplicationStatusNotificationsEnabled()).isTrue();
        assertThat(response.isInterviewNotificationsEnabled()).isTrue();
        assertThat(response.isInterviewReminderNotificationsEnabled()).isTrue();
        assertThat(response.isGeneralNotificationsEnabled()).isTrue();
        assertThat(response.getCreatedAt()).isNull();
        assertThat(response.getUpdatedAt()).isNull();
    }
}
