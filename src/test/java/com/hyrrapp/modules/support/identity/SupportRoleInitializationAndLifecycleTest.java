package com.hyrrapp.modules.support.identity;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.CustomUserDetailsService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.identity.dto.CreateSupportAssignmentRequest;
import com.hyrrapp.modules.support.identity.dto.SupportRoleAssignmentDto;
import com.hyrrapp.modules.support.identity.dto.UpdateSupportAssignmentStatusRequest;
import com.hyrrapp.modules.support.identity.entity.*;
import com.hyrrapp.modules.support.identity.repository.SupportRoleAssignmentRepository;
import com.hyrrapp.modules.support.identity.repository.SupportRoleAuditLogRepository;
import com.hyrrapp.modules.support.identity.service.SupportIdentityService;
import com.hyrrapp.modules.support.identity.service.SupportRoleInitializer;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class SupportRoleInitializationAndLifecycleTest {

    @Autowired
    private SupportRoleInitializer roleInitializer;

    @Autowired
    private SupportIdentityService supportIdentityService;

    @Autowired
    private SupportRoleAssignmentRepository assignmentRepository;

    @Autowired
    private SupportRoleAuditLogRepository auditLogRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private EntityManager entityManager;

    private User testUser;
    private User testAdminUser;
    private String uniqueSuffix;

    @BeforeEach
    public void setup() {
        uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);

        testUser = userRepository.save(User.builder()
                .firstName("Test")
                .lastName("Operator")
                .name("Test Operator")
                .email("op-" + uniqueSuffix + "@hyrrapp.com")
                .password("hashPass123")
                .role(Role.USER)
                .active(true)
                .build());

        testAdminUser = userRepository.save(User.builder()
                .firstName("Super")
                .lastName("Admin")
                .name("Super Admin")
                .email("admin-" + uniqueSuffix + "@hyrrapp.com")
                .password("hashPass123")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());
    }

    @Test
    @DisplayName("SRUI-07: Should verify only the 5 approved canonical support roles and reject unapproved candidates")
    public void testApprovedRoleCatalogAndCandidateRejection() {
        // 5 approved canonical roles
        assertTrue(roleInitializer.isApprovedRole("SUPPORT_AGENT"));
        assertTrue(roleInitializer.isApprovedRole("SUPPORT_SPECIALIST"));
        assertTrue(roleInitializer.isApprovedRole("SUPPORT_MANAGER"));
        assertTrue(roleInitializer.isApprovedRole("SUPPORT_ADMIN"));
        assertTrue(roleInitializer.isApprovedRole("SUPPORT_AUDITOR"));

        // Unapproved / rejected / deferred candidate roles
        assertFalse(roleInitializer.isApprovedRole("SUPPORT_TEAM_LEAD"));
        assertFalse(roleInitializer.isApprovedRole("CUSTOMER_SUCCESS_MANAGER"));
        assertFalse(roleInitializer.isApprovedRole("TECHNICAL_SUPPORT_SPECIALIST"));
        assertFalse(roleInitializer.isApprovedRole("BILLING_SUPPORT_SPECIALIST"));
        assertFalse(roleInitializer.isApprovedRole("TRUST_SAFETY_SPECIALIST"));
        assertFalse(roleInitializer.isApprovedRole("ESCALATION_MANAGER"));
        assertFalse(roleInitializer.isApprovedRole("MAJOR_INCIDENT_MANAGER"));
        assertFalse(roleInitializer.isApprovedRole(null));
        assertFalse(roleInitializer.isApprovedRole(""));

        // Reject unapproved role in service
        CreateSupportAssignmentRequest badRequest = CreateSupportAssignmentRequest.builder()
                .userId(testUser.getId())
                .userEmail(testUser.getEmail())
                .supportRole("SUPPORT_TEAM_LEAD")
                .scopeType("GLOBAL")
                .assignmentReason("Attempting unapproved role")
                .build();

        assertThrows(IllegalArgumentException.class, () -> {
            supportIdentityService.createAssignment(badRequest, "admin@hyrrapp.com");
        });
    }

    @Test
    @DisplayName("SRUI-07: Initialization must be idempotent on repeated executions")
    public void testIdempotentInitialization() {
        long initialCount = assignmentRepository.count();

        // Run initializer multiple times
        roleInitializer.run();
        roleInitializer.run();
        roleInitializer.run();

        long afterCount = assignmentRepository.count();
        assertEquals(initialCount, afterCount, "Repeated initialization runs must not create duplicate records");
    }

    @Test
    @DisplayName("SRUI-07: Bootstrap support admin provisioning must be idempotent and non-destructive")
    public void testBootstrapSupportAdminProvisioning() {
        // Provision for testAdminUser
        boolean provisionedFirst = roleInitializer.provisionBootstrapSupportAdmin(testAdminUser.getEmail());
        assertTrue(provisionedFirst, "First bootstrap provisioning should succeed");

        entityManager.flush();

        // Repeating for same user must be idempotent
        boolean provisionedSecond = roleInitializer.provisionBootstrapSupportAdmin(testAdminUser.getEmail());
        assertTrue(provisionedSecond, "Second bootstrap provisioning should report success idempotently");

        List<SupportRoleAssignmentEntity> adminAssignments = assignmentRepository.findByUserIdAndStatus(
                testAdminUser.getId(), SupportAssignmentStatus.ACTIVE
        );
        assertEquals(1, adminAssignments.size(), "Should have exactly one active assignment");
        assertEquals(SupportRole.SUPPORT_ADMIN, adminAssignments.get(0).getSupportRole());

        // Provision for non-existent user must fail safely without error
        boolean nonExistent = roleInitializer.provisionBootstrapSupportAdmin("unknown.ghost@hyrrapp.com");
        assertFalse(nonExistent, "Bootstrap for non-existent user should safely return false");
    }

    @Test
    @DisplayName("SRUI-07: Role lifecycle state transitions must enforce safety rules and audit logging")
    public void testRoleLifecycleTransitions() {
        CreateSupportAssignmentRequest createReq = CreateSupportAssignmentRequest.builder()
                .userId(testUser.getId())
                .userEmail(testUser.getEmail())
                .supportRole("SUPPORT_SPECIALIST")
                .scopeType("COMPANY")
                .scopeId("COMP-50")
                .assignmentReason("Tier 2 investigation specialist")
                .build();

        SupportRoleAssignmentDto created = supportIdentityService.createAssignment(createReq, testAdminUser.getEmail());
        assertNotNull(created.getAssignmentId());
        assertEquals("ACTIVE", created.getStatus());

        // 1. Suspend assignment
        UpdateSupportAssignmentStatusRequest suspendReq = UpdateSupportAssignmentStatusRequest.builder()
                .status("SUSPENDED")
                .reason("Under security audit")
                .build();

        Optional<SupportRoleAssignmentDto> suspendedOpt = supportIdentityService.updateAssignmentStatus(
                created.getAssignmentId(), suspendReq, testAdminUser.getEmail()
        );
        assertTrue(suspendedOpt.isPresent());
        assertEquals("SUSPENDED", suspendedOpt.get().getStatus());
        assertEquals("Under security audit", suspendedOpt.get().getSuspensionReason());
        assertEquals(testAdminUser.getEmail(), suspendedOpt.get().getSuspendedBy());

        // 2. Reinstate to ACTIVE
        UpdateSupportAssignmentStatusRequest reinstateReq = UpdateSupportAssignmentStatusRequest.builder()
                .status("ACTIVE")
                .reason("Audit completed successfully")
                .build();

        Optional<SupportRoleAssignmentDto> reinstatedOpt = supportIdentityService.updateAssignmentStatus(
                created.getAssignmentId(), reinstateReq, testAdminUser.getEmail()
        );
        assertTrue(reinstatedOpt.isPresent());
        assertEquals("ACTIVE", reinstatedOpt.get().getStatus());
        assertNull(reinstatedOpt.get().getSuspensionReason());

        // 3. Permanently Revoke assignment
        UpdateSupportAssignmentStatusRequest revokeReq = UpdateSupportAssignmentStatusRequest.builder()
                .status("REVOKED")
                .reason("Employee offboarded from support")
                .build();

        Optional<SupportRoleAssignmentDto> revokedOpt = supportIdentityService.updateAssignmentStatus(
                created.getAssignmentId(), revokeReq, testAdminUser.getEmail()
        );
        assertTrue(revokedOpt.isPresent());
        assertEquals("REVOKED", revokedOpt.get().getStatus());
        assertEquals("Employee offboarded from support", revokedOpt.get().getRevocationReason());

        // 4. Cannot reactivate permanently REVOKED assignment
        UpdateSupportAssignmentStatusRequest reactivateRevokedReq = UpdateSupportAssignmentStatusRequest.builder()
                .status("ACTIVE")
                .reason("Attempting illegal reactivation")
                .build();

        assertThrows(IllegalStateException.class, () -> {
            supportIdentityService.updateAssignmentStatus(
                    created.getAssignmentId(), reactivateRevokedReq, testAdminUser.getEmail()
            );
        }, "Transition from REVOKED to ACTIVE must be forbidden");
    }

    @Test
    @DisplayName("SRUI-07: UserPrincipal authority bridge must resolve active support roles and ignore inactive ones")
    public void testUserPrincipalSupportRoleBridge() {
        // Save an active SUPPORT_AGENT assignment
        SupportRoleAssignmentEntity activeAgent = assignmentRepository.save(SupportRoleAssignmentEntity.builder()
                .assignmentId("SRA-" + uniqueSuffix + "-BRIDGE-1")
                .userId(testUser.getId())
                .userEmail(testUser.getEmail())
                .supportRole(SupportRole.SUPPORT_AGENT)
                .scopeType(SupportScopeType.GLOBAL)
                .status(SupportAssignmentStatus.ACTIVE)
                .assignmentReason("Active global agent")
                .assignedBy(testAdminUser.getEmail())
                .build());

        // Save a suspended SUPPORT_MANAGER assignment
        SupportRoleAssignmentEntity suspendedManager = assignmentRepository.save(SupportRoleAssignmentEntity.builder()
                .assignmentId("SRA-" + uniqueSuffix + "-BRIDGE-2")
                .userId(testUser.getId())
                .userEmail(testUser.getEmail())
                .supportRole(SupportRole.SUPPORT_MANAGER)
                .scopeType(SupportScopeType.GLOBAL)
                .status(SupportAssignmentStatus.SUSPENDED)
                .assignmentReason("Suspended manager")
                .assignedBy(testAdminUser.getEmail())
                .build());

        // Save an expired SUPPORT_AUDITOR assignment
        SupportRoleAssignmentEntity expiredAuditor = assignmentRepository.save(SupportRoleAssignmentEntity.builder()
                .assignmentId("SRA-" + uniqueSuffix + "-BRIDGE-3")
                .userId(testUser.getId())
                .userEmail(testUser.getEmail())
                .supportRole(SupportRole.SUPPORT_AUDITOR)
                .scopeType(SupportScopeType.GLOBAL)
                .status(SupportAssignmentStatus.ACTIVE)
                .expiresAt(LocalDateTime.now().minusDays(1))
                .assignmentReason("Expired auditor")
                .assignedBy(testAdminUser.getEmail())
                .build());

        entityManager.flush();
        entityManager.clear();

        // Load via CustomUserDetailsService
        UserDetails userDetails = userDetailsService.loadUserByUsername(testUser.getEmail());
        assertTrue(userDetails instanceof UserPrincipal);
        UserPrincipal principal = (UserPrincipal) userDetails;

        Set<String> authorityNames = principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        // Must include base platform role
        assertTrue(authorityNames.contains("ROLE_USER"), "Must have standard platform ROLE_USER");

        // Must include active SUPPORT_AGENT
        assertTrue(authorityNames.contains("ROLE_SUPPORT_AGENT"), "Must have ROLE_SUPPORT_AGENT from active assignment");
        assertTrue(principal.hasSupportRole("SUPPORT_AGENT"));

        // Must NOT include suspended or expired support roles
        assertFalse(authorityNames.contains("ROLE_SUPPORT_MANAGER"), "Suspended role must NOT be granted");
        assertFalse(principal.hasSupportRole("SUPPORT_MANAGER"));

        assertFalse(authorityNames.contains("ROLE_SUPPORT_AUDITOR"), "Expired role must NOT be granted");
        assertFalse(principal.hasSupportRole("SUPPORT_AUDITOR"));
    }
}

