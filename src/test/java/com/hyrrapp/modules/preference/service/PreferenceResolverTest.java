package com.hyrrapp.modules.preference.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.preference.entity.UserPreference;
import com.hyrrapp.modules.preference.service.impl.PreferenceResolverImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PreferenceResolverTest {

    @Mock
    private UserPreferenceService userPreferenceService;

    private PreferenceResolverImpl resolver;
    private User testUser;
    private UserPreference testPref;

    @BeforeEach
    void setUp() {
        resolver = new PreferenceResolverImpl(userPreferenceService);

        testUser = User.builder().id(1L).email("user@example.com").build();

        testPref = UserPreference.builder()
                .id(10L)
                .user(testUser)
                .timezone("UTC")
                .notificationsEnabled(true)
                .applicationNotificationsEnabled(true)
                .interviewNotificationsEnabled(false)
                .emailEnabled(true)
                .realtimeEnabled(true)
                .calendarSyncEnabled(true)
                .quietHoursEnabled(false)
                .build();
    }

    @Test
    @DisplayName("Should evaluate notification category permissions correctly")
    void testIsNotificationAllowed() {
        when(userPreferenceService.getOrCreateUserPreference(1L)).thenReturn(testPref);

        assertThat(resolver.isNotificationAllowed(1L, NotificationType.APPLICATION_CREATED)).isTrue();
        assertThat(resolver.isNotificationAllowed(1L, NotificationType.INTERVIEW_CREATED)).isFalse();
    }

    @Test
    @DisplayName("Should return false when notifications globally disabled")
    void testGloballyDisabledNotification() {
        testPref.setNotificationsEnabled(false);
        when(userPreferenceService.getOrCreateUserPreference(1L)).thenReturn(testPref);

        assertThat(resolver.isNotificationAllowed(1L, NotificationType.APPLICATION_CREATED)).isFalse();
    }

    @Test
    @DisplayName("Should correctly calculate same-day quiet hours (09:00 to 17:00)")
    void testSameDayQuietHours() {
        testPref.setQuietHoursEnabled(true);
        testPref.setQuietHoursStart(LocalTime.of(9, 0));
        testPref.setQuietHoursEnd(LocalTime.of(17, 0));
        testPref.setTimezone("UTC");

        when(userPreferenceService.getOrCreateUserPreference(1L)).thenReturn(testPref);

        Instant inside = ZonedDateTime.of(2026, 9, 2, 10, 0, 0, 0, ZoneId.of("UTC")).toInstant();
        assertThat(resolver.isWithinQuietHours(1L, inside)).isTrue();

        Instant outside = ZonedDateTime.of(2026, 9, 2, 18, 0, 0, 0, ZoneId.of("UTC")).toInstant();
        assertThat(resolver.isWithinQuietHours(1L, outside)).isFalse();
    }

    @Test
    @DisplayName("Should correctly calculate overnight quiet hours (22:00 to 07:00)")
    void testOvernightQuietHours() {
        testPref.setQuietHoursEnabled(true);
        testPref.setQuietHoursStart(LocalTime.of(22, 0));
        testPref.setQuietHoursEnd(LocalTime.of(7, 0));
        testPref.setTimezone("UTC");

        when(userPreferenceService.getOrCreateUserPreference(1L)).thenReturn(testPref);

        Instant lateNight = ZonedDateTime.of(2026, 9, 2, 23, 0, 0, 0, ZoneId.of("UTC")).toInstant();
        assertThat(resolver.isWithinQuietHours(1L, lateNight)).isTrue();

        Instant earlyMorning = ZonedDateTime.of(2026, 9, 3, 4, 0, 0, 0, ZoneId.of("UTC")).toInstant();
        assertThat(resolver.isWithinQuietHours(1L, earlyMorning)).isTrue();

        Instant noon = ZonedDateTime.of(2026, 9, 3, 12, 0, 0, 0, ZoneId.of("UTC")).toInstant();
        assertThat(resolver.isWithinQuietHours(1L, noon)).isFalse();
    }

    @Test
    @DisplayName("Should convert timezone when checking quiet hours")
    void testTimezoneAwareQuietHours() {
        testPref.setQuietHoursEnabled(true);
        testPref.setQuietHoursStart(LocalTime.of(22, 0));
        testPref.setQuietHoursEnd(LocalTime.of(7, 0));
        testPref.setTimezone("Asia/Kolkata");

        when(userPreferenceService.getOrCreateUserPreference(1L)).thenReturn(testPref);

        Instant utc17 = ZonedDateTime.of(2026, 9, 2, 17, 0, 0, 0, ZoneId.of("UTC")).toInstant();
        assertThat(resolver.isWithinQuietHours(1L, utc17)).isTrue();

        Instant utc06 = ZonedDateTime.of(2026, 9, 2, 6, 0, 0, 0, ZoneId.of("UTC")).toInstant();
        assertThat(resolver.isWithinQuietHours(1L, utc06)).isFalse();
    }
}
