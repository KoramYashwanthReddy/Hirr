package com.hyrrapp.modules.preference.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.preference.config.PreferenceProperties;
import com.hyrrapp.modules.preference.dto.UserPreferenceRequest;
import com.hyrrapp.modules.preference.dto.UserPreferenceResponse;
import com.hyrrapp.modules.preference.entity.UserPreference;
import com.hyrrapp.modules.preference.repository.UserPreferenceRepository;
import com.hyrrapp.modules.preference.service.impl.UserPreferenceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserPreferenceServiceTest {

    @Mock
    private UserPreferenceRepository preferenceRepository;

    @Mock
    private UserRepository userRepository;

    private PreferenceProperties properties;
    private UserPreferenceServiceImpl service;

    private User testUser;
    private UserPreference testPref;

    @BeforeEach
    void setUp() {
        properties = new PreferenceProperties();
        service = new UserPreferenceServiceImpl(preferenceRepository, userRepository, properties);

        testUser = User.builder()
                .id(1L)
                .email("user@example.com")
                .role(Role.USER)
                .build();

        testPref = UserPreference.builder()
                .id(10L)
                .user(testUser)
                .timezone("UTC")
                .locale("en-US")
                .notificationsEnabled(true)
                .emailEnabled(true)
                .realtimeEnabled(true)
                .build();
    }

    @Test
    @DisplayName("Should get user preferences or create defaults")
    void testGetPreferences() {
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(preferenceRepository.findByUserId(1L)).thenReturn(Optional.of(testPref));

        UserPreferenceResponse response = service.getPreferences("user@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getTimezone()).isEqualTo("UTC");
        assertThat(response.isNotificationsEnabled()).isTrue();
    }

    @Test
    @DisplayName("Should update user preferences with valid request")
    void testUpdatePreferences() {
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(preferenceRepository.findByUserId(1L)).thenReturn(Optional.of(testPref));
        when(preferenceRepository.save(any(UserPreference.class))).thenAnswer(i -> i.getArgument(0));

        UserPreferenceRequest request = UserPreferenceRequest.builder()
                .timezone("Asia/Kolkata")
                .locale("en-IN")
                .notificationsEnabled(false)
                .emailEnabled(false)
                .quietHoursEnabled(true)
                .quietHoursStart(LocalTime.of(22, 0))
                .quietHoursEnd(LocalTime.of(7, 0))
                .build();

        UserPreferenceResponse response = service.updatePreferences("user@example.com", request);

        assertThat(response).isNotNull();
        assertThat(response.getTimezone()).isEqualTo("Asia/Kolkata");
        assertThat(response.isNotificationsEnabled()).isFalse();
        assertThat(response.isQuietHoursEnabled()).isTrue();
    }

    @Test
    @DisplayName("Should reject invalid timezone")
    void testRejectInvalidTimezone() {
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(preferenceRepository.findByUserId(1L)).thenReturn(Optional.of(testPref));

        UserPreferenceRequest request = UserPreferenceRequest.builder()
                .timezone("Invalid/Zone")
                .build();

        assertThatThrownBy(() -> service.updatePreferences("user@example.com", request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid timezone");
    }

    @Test
    @DisplayName("Should reject quiet hours enabled without start/end times")
    void testRejectQuietHoursWithoutTimes() {
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(preferenceRepository.findByUserId(1L)).thenReturn(Optional.of(testPref));

        UserPreferenceRequest request = UserPreferenceRequest.builder()
                .quietHoursEnabled(true)
                .build();

        assertThatThrownBy(() -> service.updatePreferences("user@example.com", request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("quietHoursStart and quietHoursEnd must be provided");
    }

    @Test
    @DisplayName("Should reset preferences to default values")
    void testResetPreferences() {
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(testUser));
        when(preferenceRepository.findByUserId(1L)).thenReturn(Optional.of(testPref));
        when(preferenceRepository.save(any(UserPreference.class))).thenAnswer(i -> i.getArgument(0));

        UserPreferenceResponse response = service.resetPreferences("user@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getTimezone()).isEqualTo("UTC");
        assertThat(response.isNotificationsEnabled()).isTrue();
        assertThat(response.isQuietHoursEnabled()).isFalse();
    }
}
