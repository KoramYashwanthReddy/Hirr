package com.hyrrapp.modules.support.identity;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.identity.entity.*;
import com.hyrrapp.modules.support.identity.repository.SupportRoleAssignmentRepository;
import com.hyrrapp.modules.support.identity.repository.SupportRoleAuditLogRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class SupportRoleAssignmentPersistenceTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SupportRoleAssignmentRepository assignmentRepository;

    @Autowired
    private SupportRoleAuditLogRepository auditLogRepository;

    @Autowired
    private EntityManager entityManager;

    private User testUser1;
    private User testUser2;
    private String uniqueSuffix;

    @BeforeEach
    public void setup() {
        uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);

        testUser1 = userRepository.save(User.builder()
                .firstName("Agent")
                .lastName("One")
                .name("Agent One")
                .email("agent1-" + uniqueSuffix + "@hyrrapp.com")
                .password("securePasswordHash")
                .role(Role.USER)
                .active(true)
                .build());

        testUser2 = userRepository.save(User.builder()
                .firstName("Admin")
                .lastName("Two")
                .name("Admin Two")
                .email("admin2-" + uniqueSuffix + "@hyrrapp.com")
                .password("securePasswordHash")
                .role(Role.ADMIN)
                .active(true)
                .build());
    }

    @Test
    @DisplayName("Should successfully persist and retrieve support role assignment with existing User identity relationship")
    public void testPersistAndRetrieveAssignment() {
        String assignmentId = "SRA-" + uniqueSuffix + "-001";

        SupportRoleAssignmentEntity entity = SupportRoleAssignmentEntity.builder()
                .assignmentId(assignmentId)
                .userId(testUser1.getId())
                .userEmail(testUser1.getEmail())
                .supportRole(SupportRole.SUPPORT_AGENT)
                .scopeType(SupportScopeType.GLOBAL)
                .scopeId(null)
                .status(SupportAssignmentStatus.ACTIVE)
                .assignmentReason("Tier 1 support coverage onboarding")
                .assignedBy(testUser2.getEmail())
                .build();

        SupportRoleAssignmentEntity saved = assignmentRepository.save(entity);
        assertNotNull(saved.getId(), "Database primary key ID should be generated");

        entityManager.flush();
        entityManager.clear();

        Optional<SupportRoleAssignmentEntity> fetched = assignmentRepository.findByAssignmentId(assignmentId);
        assertTrue(fetched.isPresent(), "Assignment should be retrievable by assignmentId");

        SupportRoleAssignmentEntity loaded = fetched.get();
        assertEquals(testUser1.getId(), loaded.getUserId());
        assertEquals(testUser1.getEmail(), loaded.getUserEmail());
        assertEquals(SupportRole.SUPPORT_AGENT, loaded.getSupportRole());
        assertEquals(SupportScopeType.GLOBAL, loaded.getScopeType());
        assertEquals(SupportAssignmentStatus.ACTIVE, loaded.getStatus());
        assertNotNull(loaded.getUser(), "Lazy user relationship should map to existing HirrApp User entity");
        assertEquals("Agent One", loaded.getUser().getName());
        assertNotNull(loaded.getCreatedAt());
        assertNotNull(loaded.getUpdatedAt());
        assertNotNull(loaded.getEffectiveFrom());
    }

    @Test
    @DisplayName("Should support all 5 canonical enterprise support roles")
    public void testAllApprovedSupportRoles() {
        SupportRole[] roles = {
                SupportRole.SUPPORT_AGENT,
                SupportRole.SUPPORT_SPECIALIST,
                SupportRole.SUPPORT_MANAGER,
                SupportRole.SUPPORT_ADMIN,
                SupportRole.SUPPORT_AUDITOR
        };

        for (int i = 0; i < roles.length; i++) {
            SupportRole role = roles[i];
            String assignmentId = "SRA-" + uniqueSuffix + "-ROLE-" + i;

            SupportRoleAssignmentEntity entity = SupportRoleAssignmentEntity.builder()
                    .assignmentId(assignmentId)
                    .userId(testUser1.getId())
                    .userEmail(testUser1.getEmail())
                    .supportRole(role)
                    .scopeType(SupportScopeType.COMPANY)
                    .scopeId("COMP-" + i)
                    .status(SupportAssignmentStatus.ACTIVE)
                    .assignmentReason("Testing role assignment for " + role)
                    .assignedBy(testUser2.getEmail())
                    .build();

            assignmentRepository.save(entity);
        }

        entityManager.flush();
        entityManager.clear();

        for (SupportRole role : roles) {
            List<SupportRoleAssignmentEntity> assignments = assignmentRepository.findBySupportRoleAndStatus(role, SupportAssignmentStatus.ACTIVE);
            assertFalse(assignments.isEmpty(), "Should find active assignment for role: " + role);
        }
    }

    @Test
    @DisplayName("Should enforce unique constraint on (user_id, support_role, scope_type, scope_id)")
    public void testDuplicateAssignmentUniquenessConstraint() {
        String assignmentId1 = "SRA-" + uniqueSuffix + "-DUP-1";
        String assignmentId2 = "SRA-" + uniqueSuffix + "-DUP-2";

        SupportRoleAssignmentEntity entity1 = SupportRoleAssignmentEntity.builder()
                .assignmentId(assignmentId1)
                .userId(testUser1.getId())
                .userEmail(testUser1.getEmail())
                .supportRole(SupportRole.SUPPORT_SPECIALIST)
                .scopeType(SupportScopeType.COMPANY)
                .scopeId("COMP-100")
                .status(SupportAssignmentStatus.ACTIVE)
                .assignmentReason("Initial assignment")
                .assignedBy(testUser2.getEmail())
                .build();

        assignmentRepository.saveAndFlush(entity1);

        SupportRoleAssignmentEntity entity2 = SupportRoleAssignmentEntity.builder()
                .assignmentId(assignmentId2)
                .userId(testUser1.getId())
                .userEmail(testUser1.getEmail())
                .supportRole(SupportRole.SUPPORT_SPECIALIST)
                .scopeType(SupportScopeType.COMPANY)
                .scopeId("COMP-100")
                .status(SupportAssignmentStatus.ACTIVE)
                .assignmentReason("Duplicate attempt with same scope")
                .assignedBy(testUser2.getEmail())
                .build();

        assertThrows(DataIntegrityViolationException.class, () -> {
            assignmentRepository.saveAndFlush(entity2);
        }, "Persisting duplicate assignment for same user, role, and scope should violate unique constraint");
    }

    @Test
    @DisplayName("Should query active unexpired assignments for user correctly")
    public void testFindActiveAssignmentsForUser() {
        // Active without expiry
        assignmentRepository.save(SupportRoleAssignmentEntity.builder()
                .assignmentId("SRA-" + uniqueSuffix + "-ACT-1")
                .userId(testUser1.getId())
                .userEmail(testUser1.getEmail())
                .supportRole(SupportRole.SUPPORT_AGENT)
                .scopeType(SupportScopeType.GLOBAL)
                .status(SupportAssignmentStatus.ACTIVE)
                .assignmentReason("Permanent active")
                .assignedBy("admin@hyrrapp.com")
                .build());

        // Active with future expiry
        assignmentRepository.save(SupportRoleAssignmentEntity.builder()
                .assignmentId("SRA-" + uniqueSuffix + "-ACT-2")
                .userId(testUser1.getId())
                .userEmail(testUser1.getEmail())
                .supportRole(SupportRole.SUPPORT_SPECIALIST)
                .scopeType(SupportScopeType.TEAM)
                .scopeId("TEAM-BILLING")
                .status(SupportAssignmentStatus.ACTIVE)
                .expiresAt(LocalDateTime.now().plusDays(30))
                .assignmentReason("Temporary specialist cover")
                .assignedBy("admin@hyrrapp.com")
                .build());

        // Expired assignment
        assignmentRepository.save(SupportRoleAssignmentEntity.builder()
                .assignmentId("SRA-" + uniqueSuffix + "-EXP")
                .userId(testUser1.getId())
                .userEmail(testUser1.getEmail())
                .supportRole(SupportRole.SUPPORT_AUDITOR)
                .scopeType(SupportScopeType.GLOBAL)
                .status(SupportAssignmentStatus.ACTIVE)
                .expiresAt(LocalDateTime.now().minusDays(1))
                .assignmentReason("Expired assignment")
                .assignedBy("admin@hyrrapp.com")
                .build());

        // Suspended assignment
        assignmentRepository.save(SupportRoleAssignmentEntity.builder()
                .assignmentId("SRA-" + uniqueSuffix + "-SUSP")
                .userId(testUser1.getId())
                .userEmail(testUser1.getEmail())
                .supportRole(SupportRole.SUPPORT_MANAGER)
                .scopeType(SupportScopeType.GLOBAL)
                .status(SupportAssignmentStatus.SUSPENDED)
                .assignmentReason("Suspended assignment")
                .assignedBy("admin@hyrrapp.com")
                .build());

        entityManager.flush();
        entityManager.clear();

        List<SupportRoleAssignmentEntity> active = assignmentRepository.findActiveAssignmentsForUser(testUser1.getId());
        assertEquals(2, active.size(), "Should only return the two valid active unexpired assignments");
    }

    @Test
    @DisplayName("Should persist and query support role audit log records")
    public void testAuditLogPersistenceAndHistory() {
        String assignmentId = "SRA-" + uniqueSuffix + "-AUDIT";

        SupportRoleAssignmentEntity assignment = assignmentRepository.save(SupportRoleAssignmentEntity.builder()
                .assignmentId(assignmentId)
                .userId(testUser1.getId())
                .userEmail(testUser1.getEmail())
                .supportRole(SupportRole.SUPPORT_ADMIN)
                .scopeType(SupportScopeType.GLOBAL)
                .status(SupportAssignmentStatus.ACTIVE)
                .assignmentReason("Admin onboarding")
                .assignedBy(testUser2.getEmail())
                .build());

        SupportRoleAuditLogEntity log1 = SupportRoleAuditLogEntity.builder()
                .auditId("AUD-" + uniqueSuffix + "-001")
                .assignmentId(assignmentId)
                .userId(testUser1.getId())
                .action("ASSIGNED")
                .previousStatus(null)
                .newStatus("ACTIVE")
                .actingAdmin(testUser2.getEmail())
                .reason("Admin onboarding approved")
                .timestamp(LocalDateTime.now().minusHours(2))
                .build();
        auditLogRepository.save(log1);

        SupportRoleAuditLogEntity log2 = SupportRoleAuditLogEntity.builder()
                .auditId("AUD-" + uniqueSuffix + "-002")
                .assignmentId(assignmentId)
                .userId(testUser1.getId())
                .action("SUSPENDED")
                .previousStatus("ACTIVE")
                .newStatus("SUSPENDED")
                .actingAdmin(testUser2.getEmail())
                .reason("Security audit hold")
                .timestamp(LocalDateTime.now().minusHours(1))
                .build();
        auditLogRepository.save(log2);

        entityManager.flush();
        entityManager.clear();

        List<SupportRoleAuditLogEntity> history = auditLogRepository.findByAssignmentIdOrderByTimestampDesc(assignmentId);
        assertEquals(2, history.size(), "Should retrieve 2 audit records");
        assertEquals("SUSPENDED", history.get(0).getAction(), "Most recent audit action should be first");
        assertEquals("ASSIGNED", history.get(1).getAction(), "Older audit action should be second");
    }
}

