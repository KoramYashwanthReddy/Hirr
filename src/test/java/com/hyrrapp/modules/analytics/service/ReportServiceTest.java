package com.hyrrapp.modules.analytics.service;

import com.hyrrapp.modules.analytics.dto.AnalyticsFilterRequest;
import com.hyrrapp.modules.analytics.dto.MonthlyReportResponse;
import com.hyrrapp.modules.analytics.repository.AnalyticsQueryRepository;
import com.hyrrapp.modules.analytics.service.impl.ReportServiceImpl;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private AnalyticsQueryRepository queryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AnalyticsService analyticsService;

    private ReportServiceImpl reportService;
    private User testUser;

    @BeforeEach
    void setUp() {
        reportService = new ReportServiceImpl(queryRepository, userRepository, analyticsService);

        testUser = User.builder()
                .id(1L)
                .email("reports@example.com")
                .role(Role.USER)
                .build();
    }

    @Test
    @DisplayName("Should generate monthly report structure")
    void testGetMonthlyReport() {
        when(userRepository.findByEmail("reports@example.com")).thenReturn(Optional.of(testUser));
        when(queryRepository.findByUserIdAndAppliedDateBetween(any(), any(), any())).thenReturn(Collections.emptyList());

        MonthlyReportResponse report = reportService.getMonthlyReport(2026, 8, "reports@example.com");

        assertThat(report).isNotNull();
        assertThat(report.getYear()).isEqualTo(2026);
        assertThat(report.getMonth()).isEqualTo(8);
        assertThat(report.getTotalApplications()).isEqualTo(0L);
    }

    @Test
    @DisplayName("Should export CSV header and format correctly")
    void testExportCsvHeader() {
        when(userRepository.findByEmail("reports@example.com")).thenReturn(Optional.of(testUser));
        when(queryRepository.findByUserIdAndAppliedDateBetween(any(), any(), any())).thenReturn(Collections.emptyList());

        byte[] csvBytes = reportService.exportApplicationsCsv(new AnalyticsFilterRequest(), "reports@example.com");
        String csvContent = new String(csvBytes, StandardCharsets.UTF_8);

        assertThat(csvContent).startsWith("Application ID,Company,Job Title,Location,Employment Type,Salary,Status,Applied Date,Created At");
    }
}
