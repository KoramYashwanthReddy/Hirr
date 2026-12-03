package com.hyrrapp.common.contract.rolehierarchy;

import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Optional;

import static com.hyrrapp.common.contract.rolehierarchy.RoleHierarchyModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoleHierarchyServiceTest {
    @Mock private RoleHierarchyDefinitionRepository repository;
    @Mock private RoleHierarchyAuditRepository audit;
    @Mock private TenantAuthorizationService tenantAuthorization;
    private RoleHierarchyService service;
    private UserPrincipal admin;

    @BeforeEach
    void setUp() {
        service = new RoleHierarchyService(repository, audit, tenantAuthorization);
        admin = UserPrincipal.builder().id(7L).email("admin@example.test").role(Role.ADMIN)
                .enabled(true).authorities(new ArrayList<>()).build();
    }

    @Test
    void rejectsIndirectCycleBeforeSave() {
        RoleHierarchyDefinitionEntity definition = draft();
        when(repository.findForUpdate(1L)).thenReturn(Optional.of(definition));

        service.addRelationship(1L, new AddRelationshipRequest("CORE_SYSTEM:ADMIN", "CORE_SYSTEM:RECRUITER", RelationshipType.PERMISSION_INHERITANCE, null), admin);
        service.addRelationship(1L, new AddRelationshipRequest("CORE_SYSTEM:RECRUITER", "COMPANY:HIRING_MANAGER", RelationshipType.PERMISSION_INHERITANCE, null), admin);

        assertThrows(RuntimeException.class, () -> service.addRelationship(1L,
                new AddRelationshipRequest("COMPANY:HIRING_MANAGER", "CORE_SYSTEM:ADMIN", RelationshipType.ROLE_COMPOSITION, null), admin));
        assertEquals(2, definition.getRelationships().size());
    }

    @Test
    void rejectsUnknownRoleBeforePersistence() {
        RoleHierarchyDefinitionEntity definition = draft();
        when(repository.findForUpdate(1L)).thenReturn(Optional.of(definition));

        assertThrows(RuntimeException.class, () -> service.addRelationship(1L,
                new AddRelationshipRequest("NOT_A_ROLE", "ADMIN", RelationshipType.PERMISSION_INHERITANCE, null), admin));
        verify(repository, never()).save(any());
    }

    @Test
    void resolvesDiamondGraphDeterministicallyWithoutDuplicateReachability() {
        RoleHierarchyDefinitionEntity definition = draft();
        definition.setStatus(DefinitionStatus.PUBLISHED);
        definition.setVersion(3);
        add(definition, "CORE_SYSTEM:ADMIN", "CORE_SYSTEM:RECRUITER");
        add(definition, "CORE_SYSTEM:ADMIN", "COMPANY:HIRING_MANAGER");
        add(definition, "CORE_SYSTEM:RECRUITER", "COMPANY:INTERVIEWER");
        add(definition, "COMPANY:HIRING_MANAGER", "COMPANY:INTERVIEWER");
        when(repository.findByTenantIdIsNullAndStatus(DefinitionStatus.PUBLISHED)).thenReturn(java.util.List.of());
        when(repository.findByTenantIdAndStatus(9L, DefinitionStatus.PUBLISHED)).thenReturn(java.util.List.of(definition));
        doNothing().when(tenantAuthorization).validateTenantAccess(9L, admin);

        ResolutionResponse result = service.resolve(9L, "CORE_SYSTEM:ADMIN", admin);

        assertEquals(java.util.List.of("COMPANY:HIRING_MANAGER", "COMPANY:INTERVIEWER", "CORE_SYSTEM:RECRUITER"), result.reachableRoles());
        assertEquals(3, result.hierarchyVersion());
        assertEquals(4, result.paths().size());
    }

    private RoleHierarchyDefinitionEntity draft() {
        return RoleHierarchyDefinitionEntity.builder().id(1L).tenantId(9L).name("test")
                .version(1).status(DefinitionStatus.DRAFT).createdBy("test").relationships(new ArrayList<>()).build();
    }

    private void add(RoleHierarchyDefinitionEntity definition, String from, String to) {
        definition.addRelationship(RoleHierarchyRelationshipEntity.builder().inheritingRole(from).inheritedRole(to)
                .relationshipType(RelationshipType.PERMISSION_INHERITANCE).provenance("test").build());
    }
}
