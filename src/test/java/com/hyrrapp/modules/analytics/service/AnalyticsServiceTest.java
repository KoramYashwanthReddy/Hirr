package com.hyrrapp.modules.analytics.service;

import com.hyrrapp.modules.analytics.dto.*;
import com.hyrrapp.modules.analytics.repository.AnalyticsQueryRepository;
import com.hyrrapp.modules.analytics.service.impl.AnalyticsServiceImpl;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.preference.service.UserPreferenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private AnalyticsQueryRepository queryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserPreferenceService preferenceService;

    private AnalyticsServiceImpl analyticsService;
    private User testUser;

    @BeforeEach
    void setUp() {
        analyticsService = new AnalyticsServiceImpl(queryRepository, userRepository, preferenceService);

        testUser = User.builder()
                .id(1L)
                .email("analytics@example.com")
                .role(Role.USER)
                .build();
    }

    @Test
    @DisplayName("Should calculate overview analytics correctly without division by zero")
    void testGetOverview() {
        when(userRepository.findByEmail("analytics@example.com")).thenReturn(Optional.of(testUser));
        when(queryRepository.countByUserId(1L)).thenReturn(10L);
        when(queryRepository.countActiveByUserId(1L)).thenReturn(6L);
        when(queryRepository.countInterviewsByUserId(1L)).thenReturn(4L);
        when(queryRepository.countByUserIdAndStatus(1L, ApplicationStatus.OFFER)).thenReturn(2L);
        when(queryRepository.countByUserIdAndStatus(1L, ApplicationStatus.REJECTED)).thenReturn(3L);
        when(queryRepository.countByUserIdAndStatus(1L, ApplicationStatus.WITHDRAWN)).thenReturn(1L);

        AnalyticsOverviewResponse response = analyticsService.getOverview("analytics@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getTotalApplications()).isEqualTo(10L);
        assertThat(response.getActiveApplications()).isEqualTo(6L);
        assertThat(response.getInterviews()).isEqualTo(4L);
        assertThat(response.getOffers()).isEqualTo(2L);
        assertThat(response.getInterviewRate()).isEqualTo(new BigDecimal("40.00"));
        assertThat(response.getOfferRate()).isEqualTo(new BigDecimal("20.00"));
    }

    @Test
    @DisplayName("Should handle empty dataset safely with zero values")
    void testEmptyDatasetHandling() {
        when(userRepository.findByEmail("analytics@example.com")).thenReturn(Optional.of(testUser));
        when(queryRepository.countByUserId(1L)).thenReturn(0L);

        AnalyticsOverviewResponse response = analyticsService.getOverview("analytics@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getTotalApplications()).isEqualTo(0L);
        assertThat(response.getInterviewRate()).isEqualTo(new BigDecimal("0.00"));
        assertThat(response.getOfferRate()).isEqualTo(new BigDecimal("0.00"));
    }
}
