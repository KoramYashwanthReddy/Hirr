package com.hyrrapp.modules.analytics.integration;

import com.hyrrapp.modules.analytics.dto.AnalyticsOverviewResponse;
import com.hyrrapp.modules.analytics.dto.ApplicationFunnelResponse;
import com.hyrrapp.modules.analytics.dto.ConversionRateResponse;
import com.hyrrapp.modules.analytics.service.AnalyticsService;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AnalyticsIntegrationTest {

    @Autowired
    private AnalyticsService analyticsService;

    @Autowired
    private JobApplicationRepository applicationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User userA;
    private User userB;

    @BeforeEach
    void setUp() {
        userA = userRepository.findByEmail("usera.analytics@example.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("User A Analytics")
                        .email("usera.analytics@example.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .firstName("User")
                        .lastName("A")
                        .role(Role.USER)
                        .active(true)
                        .enabled(true)
                        .build())
        );

        userB = userRepository.findByEmail("userb.analytics@example.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("User B Analytics")
                        .email("userb.analytics@example.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .firstName("User")
                        .lastName("B")
                        .role(Role.USER)
                        .active(true)
                        .enabled(true)
                        .build())
        );

        // Populate User A data
        applicationRepository.save(JobApplication.builder()
                .user(userA)
                .companyName("Acme Corp")
                .jobTitle("Software Engineer")
                .location("Remote")
                .employmentType(EmploymentType.FULL_TIME)
                .status(ApplicationStatus.APPLIED)
                .appliedDate(LocalDate.now().minusDays(5))
                .build());

        applicationRepository.save(JobApplication.builder()
                .user(userA)
                .companyName("Beta Systems")
                .jobTitle("Backend Developer")
                .location("New York")
                .employmentType(EmploymentType.FULL_TIME)
                .status(ApplicationStatus.OFFER)
                .appliedDate(LocalDate.now().minusDays(10))
                .build());

        // Populate User B data
        applicationRepository.save(JobApplication.builder()
                .user(userB)
                .companyName("Gamma LLC")
                .jobTitle("DevOps Engineer")
                .status(ApplicationStatus.REJECTED)
                .appliedDate(LocalDate.now().minusDays(3))
                .build());
    }

    @Test
    @DisplayName("Should return user-scoped analytics overview for User A")
    void testUserScopedOverview() {
        AnalyticsOverviewResponse overviewA = analyticsService.getOverview(userA.getEmail());

        assertThat(overviewA).isNotNull();
        assertThat(overviewA.getTotalApplications()).isEqualTo(2L);
        assertThat(overviewA.getOffers()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should isolate analytics data between User A and User B (IDOR protection)")
    void testUserIsolation() {
        AnalyticsOverviewResponse overviewA = analyticsService.getOverview(userA.getEmail());
        AnalyticsOverviewResponse overviewB = analyticsService.getOverview(userB.getEmail());

        assertThat(overviewA.getTotalApplications()).isEqualTo(2L);
        assertThat(overviewB.getTotalApplications()).isEqualTo(1L);
        assertThat(overviewB.getOffers()).isEqualTo(0L);
        assertThat(overviewB.getRejections()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should calculate funnel analytics for User A")
    void testFunnelAnalytics() {
        ApplicationFunnelResponse funnel = analyticsService.getFunnel(userA.getEmail());

        assertThat(funnel).isNotNull();
        assertThat(funnel.getTotalApplications()).isEqualTo(2L);
        assertThat(funnel.getStages()).hasSize(ApplicationStatus.values().length);
    }
}
