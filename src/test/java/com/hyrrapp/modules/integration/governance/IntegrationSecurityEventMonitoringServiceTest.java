package com.hyrrapp.modules.integration.governance;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertIncident;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertIncidentRepository;
import com.hyrrapp.modules.integration.governance.dto.SecurityEventAlertDto;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import com.hyrrapp.modules.integration.governance.service.IntegrationSecurityEventMonitoringService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationSecurityEventMonitoringServiceTest {

    @Mock
    private IntegrationAlertIncidentRepository alertIncidentRepository;

    @InjectMocks
    private IntegrationSecurityEventMonitoringService monitoringService;

    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrr.app")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
    }

    @Test
    void testRecordSecurityIncident_CreatesNewIncident() {
        when(alertIncidentRepository.findByFingerprintAndStatusIn(anyString(), anyCollection()))
                .thenReturn(Optional.empty());

        ArgumentCaptor<IntegrationAlertIncident> captor = ArgumentCaptor.forClass(IntegrationAlertIncident.class);
        when(alertIncidentRepository.save(captor.capture())).thenAnswer(inv -> inv.getArgument(0));

        monitoringService.recordSecurityIncident(
                100L, 2L,
                GovernanceEventType.UNAUTHORIZED_ACCESS_ATTEMPT,
                GovernanceEventSeverity.HIGH,
                "Unauthorized access to tenant resources"
        );

        IntegrationAlertIncident saved = captor.getValue();
        assertNotNull(saved);
        assertEquals("gov:sec:unauthorized_access_attempt:100", saved.getFingerprint());
        assertEquals(AlertSeverity.ERROR, saved.getSeverity());
        assertEquals(AlertStatus.ACTIVE, saved.getStatus());
        assertEquals(1, saved.getOccurrenceCount());
        assertEquals("INTEGRATION_GOVERNANCE", saved.getComponentType());
    }

    @Test
    void testRecordSecurityIncident_DeduplicatesAndIncrementsExisting() {
        IntegrationAlertIncident existing = IntegrationAlertIncident.builder()
                .id(50L)
                .fingerprint("gov:sec:unauthorized_access_attempt:100")
                .occurrenceCount(3)
                .status(AlertStatus.ACTIVE)
                .lastDetectedAt(LocalDateTime.now().minusHours(1))
                .build();

        when(alertIncidentRepository.findByFingerprintAndStatusIn(anyString(), anyCollection()))
                .thenReturn(Optional.of(existing));
        when(alertIncidentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        monitoringService.recordSecurityIncident(
                100L, 2L,
                GovernanceEventType.UNAUTHORIZED_ACCESS_ATTEMPT,
                GovernanceEventSeverity.HIGH,
                "Subsequent unauthorized attempt detected"
        );

        assertEquals(4, existing.getOccurrenceCount());
        assertNotNull(existing.getLastDetectedAt());
        assertEquals("Subsequent unauthorized attempt detected", existing.getSummary());
    }

    @Test
    void testGetSecurityEvents_ReturnsMappedDtos() {
        IntegrationAlertIncident incident = IntegrationAlertIncident.builder()
                .id(1L)
                .fingerprint("gov:sec:incident:1")
                .componentName("Security Governance Monitor")
                .title("Security Governance Alert: INCIDENT")
                .summary("Cross-tenant violation")
                .severity(AlertSeverity.ERROR)
                .status(AlertStatus.ACTIVE)
                .occurrenceCount(5)
                .firstDetectedAt(LocalDateTime.now().minusDays(1))
                .lastDetectedAt(LocalDateTime.now())
                .build();

        when(alertIncidentRepository.searchIncidents(anyBoolean(), any(), any(), any(), eq("INTEGRATION_GOVERNANCE"), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(incident)));

        Page<SecurityEventAlertDto> page = monitoringService.getSecurityEvents(adminPrincipal, null, PageRequest.of(0, 10));

        assertNotNull(page);
        assertEquals(1, page.getTotalElements());
        SecurityEventAlertDto dto = page.getContent().get(0);
        assertEquals("gov:sec:incident:1", dto.getFingerprint());
        assertEquals(5, dto.getOccurrenceCount());
    }
}
