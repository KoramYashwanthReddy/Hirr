package com.hyrrapp.modules.integration.governance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.governance.dto.CompliancePolicyDto;
import com.hyrrapp.modules.integration.governance.dto.CreateCompliancePolicyRequest;
import com.hyrrapp.modules.integration.governance.dto.UpdateCompliancePolicyRequest;
import com.hyrrapp.modules.integration.governance.entity.IntegrationCompliancePolicy;
import com.hyrrapp.modules.integration.governance.model.CompliancePolicyCategory;
import com.hyrrapp.modules.integration.governance.model.CompliancePolicyStatus;
import com.hyrrapp.modules.integration.governance.repository.IntegrationCompliancePolicyRepository;
import com.hyrrapp.modules.integration.governance.service.IntegrationCompliancePolicyService;
import com.hyrrapp.modules.integration.governance.service.IntegrationGovernanceAuditService;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationCompliancePolicyServiceTest {

    @Mock
    private IntegrationCompliancePolicyRepository policyRepository;

    @Mock
    private IntegrationGovernanceAuditService auditService;

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private IntegrationCompliancePolicyService policyService;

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
    void testCreatePolicy_Success() {
        when(policyRepository.findFirstByCategoryAndCompanyIdIsNullAndStatusOrderByVersionDesc(any(), any()))
                .thenReturn(Optional.empty());

        when(policyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CreateCompliancePolicyRequest req = new CreateCompliancePolicyRequest();
        req.setCategory(CompliancePolicyCategory.AUDIT_RETENTION);
        req.setPolicyName("SOC2 Retention Standard");
        req.setDescription("Enforces 365-day retention");
        req.setRulesJson("{\"retentionDays\": 365}");

        CompliancePolicyDto created = policyService.createPolicy(adminPrincipal, req);

        assertNotNull(created);
        assertEquals(1, created.getVersion());
        assertEquals(CompliancePolicyStatus.ACTIVE, created.getStatus());
        assertEquals("SOC2 Retention Standard", created.getPolicyName());
        verify(auditService).recordEvent(any());
    }

    @Test
    void testCreatePolicy_ReplacesAndSupersedesPrevious() {
        IntegrationCompliancePolicy existing = IntegrationCompliancePolicy.builder()
                .id(10L)
                .category(CompliancePolicyCategory.AUDIT_RETENTION)
                .version(1)
                .status(CompliancePolicyStatus.ACTIVE)
                .build();

        when(policyRepository.findFirstByCategoryAndCompanyIdIsNullAndStatusOrderByVersionDesc(any(), any()))
                .thenReturn(Optional.of(existing));

        when(policyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CreateCompliancePolicyRequest req = new CreateCompliancePolicyRequest();
        req.setCategory(CompliancePolicyCategory.AUDIT_RETENTION);
        req.setPolicyName("Updated Retention Policy");
        req.setRulesJson("{\"retentionDays\": 730}");

        CompliancePolicyDto created = policyService.createPolicy(adminPrincipal, req);

        assertEquals(2, created.getVersion());
        assertEquals(CompliancePolicyStatus.SUPERSEDED, existing.getStatus());
        verify(policyRepository, atLeast(2)).save(any());
    }

    @Test
    void testCreatePolicy_RejectsInvalidRetentionBounds() {
        CreateCompliancePolicyRequest req = new CreateCompliancePolicyRequest();
        req.setCategory(CompliancePolicyCategory.AUDIT_RETENTION);
        req.setPolicyName("Invalid Retention");
        req.setRulesJson("{\"retentionDays\": 10}"); // Below 30 days minimum!

        assertThrows(IllegalArgumentException.class, () -> policyService.createPolicy(adminPrincipal, req));
    }

    @Test
    void testUpdatePolicy_Success() {
        IntegrationCompliancePolicy existing = IntegrationCompliancePolicy.builder()
                .id(1L)
                .category(CompliancePolicyCategory.SENSITIVE_DATA_REDACTION)
                .policyName("Redaction Rules")
                .rulesJson("{\"redactTokens\": true}")
                .status(CompliancePolicyStatus.ACTIVE)
                .build();

        when(policyRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(policyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UpdateCompliancePolicyRequest updateReq = new UpdateCompliancePolicyRequest();
        updateReq.setDescription("Updated description");
        updateReq.setRulesJson("{\"redactTokens\": true, \"maskEmails\": true}");

        CompliancePolicyDto updated = policyService.updatePolicy(adminPrincipal, 1L, updateReq);

        assertNotNull(updated);
        assertEquals("Updated description", updated.getDescription());
        verify(auditService).recordEvent(any());
    }
}
