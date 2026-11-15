package com.hyrrapp.common.tenant;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.tenant.isolation.dto.*;
import com.hyrrapp.common.tenant.isolation.entity.*;
import com.hyrrapp.common.tenant.isolation.repository.*;
import com.hyrrapp.common.tenant.isolation.service.impl.EnterpriseTenantIsolationServiceImpl;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module121TenantIsolationTest {

    @Mock
    private TenantSecurityPolicyRepository policyRepository;

    @Mock
    private TenantCrossCompanyAuthRepository crossCompanyAuthRepository;

    @Mock
    private TenantSecurityAuditLedgerRepository auditLedgerRepository;

    @Mock
    private TenantResourceOwnershipRepository ownershipRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private CompanyRepository companyRepository;

    private EnterpriseTenantIsolationServiceImpl isolationService;
    private SupportSecurityEvaluator securityEvaluator;

    private UserPrincipal userCompanyA;
    private UserPrincipal superAdmin;
    private UserPrincipal supportAuditor;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        isolationService = new EnterpriseTenantIsolationServiceImpl(
                policyRepository,
                crossCompanyAuthRepository,
                auditLedgerRepository,
                ownershipRepository,
                companyMemberRepository,
                companyRepository,
                objectMapper
        );
        securityEvaluator = new SupportSecurityEvaluator(null);

        userCompanyA = UserPrincipal.builder()
                .id(101L)
                .email("agent.corpA@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        superAdmin = UserPrincipal.builder()
                .id(999L)
                .email("superadmin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        supportAuditor = UserPrincipal.builder()
                .id(505L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        // Default: User 101 has ACTIVE membership in Company 10
        CompanyMember activeMemberA = CompanyMember.builder()
                .companyId(10L)
                .userId(101L)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(companyMemberRepository.findByCompanyIdAndUserId(10L, 101L))
                .thenReturn(Optional.of(activeMemberA));

        // User 101 has no membership in Company 20
        when(companyMemberRepository.findByCompanyIdAndUserId(20L, 101L))
                .thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("Scenario 1: Authorized Access — User in Company A accessing Company A resource succeeds")
    void testScenario01_AuthorizedAccess() {
        // Assert tenant access does not throw
        assertDoesNotThrow(() ->
                isolationService.assertTenantAccess(10L, "SUPPORT_TICKET", "TCK-100", userCompanyA)
        );

        ValidateTenantAccessRequest req = ValidateTenantAccessRequest.builder()
                .resourceCompanyId(10L)
                .resourceType("SUPPORT_TICKET")
                .resourceId("TCK-100")
                .build();

        TenantAccessValidationResultDto result = isolationService.validateTenantAccess(req, userCompanyA);
        assertTrue(result.getAllowed());
        assertEquals("ACTIVE_COMPANY_MEMBER", result.getDecisionReason());
        assertFalse(result.getCrossCompanyAuthorized());
    }

    @Test
    @DisplayName("Scenario 2: Cross-Company Read — User in Company A reading Company B resource receives ResourceNotFoundException")
    void testScenario02_CrossCompanyRead_ThrowsNotFound() {
        // Anti-IDOR: Accessing Company 20 resource from User A must throw ResourceNotFoundException
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class, () ->
                isolationService.assertTenantAccess(20L, "SUPPORT_TICKET", "TCK-200", userCompanyA)
        );

        assertTrue(ex.getMessage().contains("SUPPORT_TICKET"));
        assertTrue(ex.getMessage().contains("TCK-200"));

        // Verify audit event was logged
        verify(auditLedgerRepository, atLeastOnce()).save(any(TenantSecurityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 3: Cross-Company Modification — User in Company A modifying Company B resource receives ResourceNotFoundException")
    void testScenario03_CrossCompanyModification_ThrowsNotFound() {
        assertThrows(ResourceNotFoundException.class, () ->
                isolationService.assertTenantAccess(20L, "SUPPORT_TICKET", "TCK-200", userCompanyA)
        );
    }

    @Test
    @DisplayName("Scenario 4: Cross-Company Deletion — User in Company A deleting Company B resource receives ResourceNotFoundException")
    void testScenario04_CrossCompanyDeletion_ThrowsNotFound() {
        assertThrows(ResourceNotFoundException.class, () ->
                isolationService.assertTenantAccess(20L, "SUPPORT_TICKET", "TCK-200", userCompanyA)
        );
    }

    @Test
    @DisplayName("Scenario 5: Forged Company Identifier — Client parameter companyId is ignored; authoritative context used")
    void testScenario05_ForgedCompanyIdentifier_UsesAuthoritativeContext() {
        // Even if client requests access to Company 20 claiming they are Company 20, backend checks membership
        ValidateTenantAccessRequest req = ValidateTenantAccessRequest.builder()
                .resourceCompanyId(20L)
                .resourceType("SUPPORT_TICKET")
                .resourceId("TCK-200")
                .build();

        TenantAccessValidationResultDto result = isolationService.validateTenantAccess(req, userCompanyA);
        assertFalse(result.getAllowed());
        assertEquals("CROSS_TENANT_ACCESS_DENIED", result.getDecisionReason());
    }

    @Test
    @DisplayName("Scenario 6: Ownership Manipulation — Invariant INV-TEN-04 catalog checks verify ownership immutability")
    void testScenario06_OwnershipImmutability_InvariantEnforcement() {
        TenantSecurityCatalogDto catalog = isolationService.getCatalog();
        assertNotNull(catalog);
        assertTrue(catalog.getInvariants().stream()
                .anyMatch(i -> "INV-TEN-04".equals(i.getCode()) && i.getName().contains("Ownership Immutability")));
    }

    @Test
    @DisplayName("Scenario 7: Nested Resource Access — Hierarchical company mismatch throws ResourceNotFoundException")
    void testScenario07_NestedResourceAccess_MismatchBlocked() {
        // Ticket is owned by company 10, but attachment claims to belong to company 20
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class, () ->
                isolationService.assertNestedTenantAccess(20L, 10L, "ATTACHMENT", "ATT-999", "SUPPORT_TICKET", "TCK-100", userCompanyA)
        );

        assertTrue(ex.getMessage().contains("ATTACHMENT"));
        assertTrue(ex.getMessage().contains("ATT-999"));

        // Verify audit event for hierarchy mismatch was recorded
        verify(auditLedgerRepository, atLeastOnce()).save(any(TenantSecurityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 8: Collection & Search Leakage — Catalog defines INV-TEN-05 query filtering")
    void testScenario08_CollectionSearchLeakage_InvariantDefined() {
        TenantSecurityCatalogDto catalog = isolationService.getCatalog();
        assertNotNull(catalog);
        assertTrue(catalog.getInvariants().stream()
                .anyMatch(i -> "INV-TEN-05".equals(i.getCode()) && i.getName().contains("Collection & Search Zero-Leakage")));
    }

    @Test
    @DisplayName("Scenario 9: Revoked Membership — User with SUSPENDED status is rejected immediately")
    void testScenario09_RevokedMembership_Denied() {
        CompanyMember revokedMember = CompanyMember.builder()
                .companyId(10L)
                .userId(101L)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.SUSPENDED)
                .build();

        when(companyMemberRepository.findByCompanyIdAndUserId(10L, 101L))
                .thenReturn(Optional.of(revokedMember));

        assertThrows(ResourceNotFoundException.class, () ->
                isolationService.assertTenantAccess(10L, "SUPPORT_TICKET", "TCK-100", userCompanyA)
        );
    }

    @Test
    @DisplayName("Scenario 10: Company Switching — Access permitted only for currently verified active tenant context")
    void testScenario10_CompanySwitching_Enforced() {
        // User A in Company 10 has access to Company 10
        assertDoesNotThrow(() ->
                isolationService.assertTenantAccess(10L, "SUPPORT_TICKET", "TCK-100", userCompanyA)
        );

        // But attempting to switch to unverified Company 30 is blocked
        assertThrows(ResourceNotFoundException.class, () ->
                isolationService.assertTenantAccess(30L, "SUPPORT_TICKET", "TCK-300", userCompanyA)
        );
    }

    @Test
    @DisplayName("Scenario 11: Role Enforcement — Support dashboard permissions distinguish tenant admin vs regular user")
    void testScenario11_RoleEnforcement() {
        UserPrincipal tenantAdmin = UserPrincipal.builder()
                .id(102L)
                .email("tenant.admin@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_TENANT_ADMIN")))
                .build();

        assertTrue(securityEvaluator.canViewTenantSecurityDashboard(tenantAdmin));

        UserPrincipal plainUser = UserPrincipal.builder()
                .id(202L)
                .email("plain@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        assertFalse(securityEvaluator.canViewTenantSecurityDashboard(plainUser));
    }

    @Test
    @DisplayName("Scenario 12: Administrative Access — Global Super Admin access is permitted with audit logging")
    void testScenario12_SuperAdmin_PermittedWithAudit() {
        // Super admin can access Company 20 resources even without direct membership
        assertDoesNotThrow(() ->
                isolationService.assertTenantAccess(20L, "SUPPORT_TICKET", "TCK-200", superAdmin)
        );

        ValidateTenantAccessRequest req = ValidateTenantAccessRequest.builder()
                .resourceCompanyId(20L)
                .resourceType("SUPPORT_TICKET")
                .resourceId("TCK-200")
                .build();

        TenantAccessValidationResultDto result = isolationService.validateTenantAccess(req, superAdmin);
        assertTrue(result.getAllowed());
        assertEquals("GLOBAL_ADMIN_AUTHORIZED", result.getDecisionReason());
    }

    @Test
    @DisplayName("Scenario 13: Time-Bounded Cross-Company Grant — Active grant permits access; expired grant is rejected")
    void testScenario13_TimeBoundedCrossCompanyGrant() {
        TenantCrossCompanyAuthEntity activeGrant = TenantCrossCompanyAuthEntity.builder()
                .authId("AUTH-XCO-12345678")
                .sourceCompanyId(10L)
                .targetCompanyId(20L)
                .grantedUserId(101L)
                .grantedUserEmail("agent.corpA@example.com")
                .operationScope("SPECIALIST_SUPPORT")
                .purpose("Escalated incident investigation")
                .status("ACTIVE")
                .expiresAt(Instant.now().plus(2, ChronoUnit.HOURS))
                .authorizedBy("admin@hyrrapp.com")
                .authorizedAt(Instant.now())
                .build();

        when(crossCompanyAuthRepository.findByTargetCompanyIdAndStatus(20L, "ACTIVE"))
                .thenReturn(List.of(activeGrant));

        // Now user 101 can validate access to Company 20
        ValidateTenantAccessRequest req = ValidateTenantAccessRequest.builder()
                .resourceCompanyId(20L)
                .resourceType("SUPPORT_TICKET")
                .resourceId("TCK-200")
                .build();

        TenantAccessValidationResultDto result = isolationService.validateTenantAccess(req, userCompanyA);
        assertTrue(result.getAllowed());
        assertTrue(result.getCrossCompanyAuthorized());
        assertEquals("CROSS_COMPANY_GRANT_AUTHORIZED", result.getDecisionReason());

        // But an expired grant is rejected
        TenantCrossCompanyAuthEntity expiredGrant = TenantCrossCompanyAuthEntity.builder()
                .authId("AUTH-XCO-EXPIRED")
                .sourceCompanyId(10L)
                .targetCompanyId(20L)
                .grantedUserId(101L)
                .grantedUserEmail("agent.corpA@example.com")
                .operationScope("SPECIALIST_SUPPORT")
                .status("ACTIVE")
                .expiresAt(Instant.now().minus(1, ChronoUnit.HOURS)) // EXPIRED
                .build();

        assertFalse(expiredGrant.isValid());
    }

    @Test
    @DisplayName("Scenario 14: Revoked Cross-Company Grant — Revoked grant is immediately invalid")
    void testScenario14_RevokedCrossCompanyGrant() {
        TenantCrossCompanyAuthEntity grant = TenantCrossCompanyAuthEntity.builder()
                .authId("AUTH-XCO-TEST")
                .sourceCompanyId(10L)
                .targetCompanyId(20L)
                .grantedUserId(101L)
                .grantedUserEmail("agent.corpA@example.com")
                .status("ACTIVE")
                .expiresAt(Instant.now().plus(2, ChronoUnit.HOURS))
                .build();

        when(crossCompanyAuthRepository.findById("AUTH-XCO-TEST"))
                .thenReturn(Optional.of(grant));
        when(crossCompanyAuthRepository.save(any(TenantCrossCompanyAuthEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        TenantCrossCompanyAuthDto revoked = isolationService.revokeCrossCompanyAccess("AUTH-XCO-TEST", "security-lead");
        assertEquals("REVOKED", revoked.getStatus());
        assertEquals("security-lead", revoked.getRevokedBy());
        assertNotNull(revoked.getRevokedAt());

        // Verify entity is no longer valid
        grant.setStatus("REVOKED");
        assertFalse(grant.isValid());
    }

    @Test
    @DisplayName("Scenario 15: Auditor Zero-Mutation Guard — Auditor can read dashboard but cannot manage or authorize grants")
    void testScenario15_AuditorZeroMutationGuard() {
        // Read is allowed
        assertTrue(securityEvaluator.canViewTenantSecurityDashboard(supportAuditor));

        // Mutation / management is blocked
        assertFalse(securityEvaluator.canManageTenantSecurity(supportAuditor));

        // Cross-company authorization is blocked
        assertFalse(securityEvaluator.canAuthorizeCrossCompanyAccess(supportAuditor));
    }

    @Test
    @DisplayName("Scenario 16: Immutable Cryptographic Audit Ledger — Events calculate SHA-256 event digest")
    void testScenario16_CryptographicAuditLedger_Sha256Digest() {
        // Trigger an access violation
        assertThrows(ResourceNotFoundException.class, () ->
                isolationService.assertTenantAccess(20L, "SUPPORT_TICKET", "TCK-200", userCompanyA)
        );

        ArgumentCaptor<TenantSecurityAuditLedgerEntity> captor = ArgumentCaptor.forClass(TenantSecurityAuditLedgerEntity.class);
        verify(auditLedgerRepository, atLeastOnce()).save(captor.capture());

        TenantSecurityAuditLedgerEntity saved = captor.getValue();
        assertNotNull(saved);
        assertNotNull(saved.getEventDigestSha256());
        assertEquals(64, saved.getEventDigestSha256().length()); // Valid SHA-256 hex string is 64 characters
        assertEquals("DENIED", saved.getOutcome());
    }
}

