package com.hyrrapp.common.iam.accessrequest;

import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.time.Instant;

import static com.hyrrapp.common.iam.accessrequest.AccessRequestModels.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AccessRequestSubmissionGateTest {
    @Test
    void temporalWindowIsBoundToOwnedDraftAndChangesDigest() {
        var requests = mock(AccessRequestRepository.class);
        var outbox = mock(ProcessingOutboxEventRepository.class);
        var service = new AccessRequestService(requests, mock(AccessRequestItemRepository.class), mock(ApprovalTaskRepository.class),
                mock(RoleRegistryService.class), mock(PermissionRegistryService.class), mock(CompanyMemberRepository.class),
                mock(TenantAuthorizationService.class), outbox);
        var actor = UserPrincipal.builder().id(1L).role(Role.ADMIN).enabled(true).build();
        var request = AccessRequestEntity.builder().id(7L).requesterId(1L).status(RequestStatus.DRAFT)
                .requestDigest("a".repeat(64)).build();
        when(requests.findByIdForUpdate(7L)).thenReturn(Optional.of(request));
        Instant start = Instant.now().plusSeconds(60);
        Instant end = start.plusSeconds(60);
        assertThrows(com.hyrrapp.common.exception.BadRequestException.class,
                () -> service.setTemporalWindow(7L, new TemporalWindowRequest(start, start, 0L), actor));
        var response = service.setTemporalWindow(7L, new TemporalWindowRequest(start, end, 0L), actor);
        assertEquals(end, response.validUntil());
        org.junit.jupiter.api.Assertions.assertNotEquals("a".repeat(64), response.requestDigest());
        verify(outbox).save(any());
    }
    @Test
    void decisionForWithdrawnRequestIsRejected() {
        var requests = mock(AccessRequestRepository.class);
        var tasks = mock(ApprovalTaskRepository.class);
        var tenants = mock(TenantAuthorizationService.class);
        var service = new AccessRequestService(requests, mock(AccessRequestItemRepository.class), tasks,
                mock(RoleRegistryService.class), mock(PermissionRegistryService.class),
                mock(CompanyMemberRepository.class), tenants, mock(ProcessingOutboxEventRepository.class));
        var actor = UserPrincipal.builder().id(2L).role(Role.USER).enabled(true).build();
        var task = ApprovalTaskEntity.builder().id(3L).requestId(7L).approverId(2L)
                .status(TaskStatus.PENDING).dueAt(java.time.Instant.now().plusSeconds(60)).build();
        when(tasks.findByIdForUpdate(3L)).thenReturn(Optional.of(task));
        when(requests.findByIdForUpdate(7L)).thenReturn(Optional.of(AccessRequestEntity.builder()
                .id(7L).status(RequestStatus.WITHDRAWN).build()));
        var decision = new DecisionRequest(Decision.APPROVE, "Approval", "a".repeat(64), 0L);

        assertThrows(com.hyrrapp.common.exception.BadRequestException.class, () -> service.decide(3L, decision, actor));
        assertEquals(TaskStatus.PENDING, task.getStatus());
        verifyNoInteractions(tenants);
    }

    @Test
    void submissionCannotCreateApprovalTasksWithoutVerifiedWorkflowAuthority() {
        var requests = mock(AccessRequestRepository.class);
        var items = mock(AccessRequestItemRepository.class);
        var tasks = mock(ApprovalTaskRepository.class);
        var roles = mock(RoleRegistryService.class);
        var permissions = mock(PermissionRegistryService.class);
        var members = mock(CompanyMemberRepository.class);
        var tenants = mock(TenantAuthorizationService.class);
        var outbox = mock(ProcessingOutboxEventRepository.class);
        var service = new AccessRequestService(requests, items, tasks, roles, permissions, members, tenants, outbox);
        var actor = UserPrincipal.builder().id(1L).role(Role.ADMIN).enabled(true).build();
        var request = AccessRequestEntity.builder().id(7L).requesterId(1L).beneficiaryId(1L)
                .scopeType(ScopeType.PLATFORM).status(RequestStatus.DRAFT).requestDigest("a".repeat(64)).build();
        when(requests.findByIdForUpdate(7L)).thenReturn(Optional.of(request));
        when(items.findByRequestIdOrderByIdAsc(7L)).thenReturn(List.of(
                AccessRequestItemEntity.builder().itemType(ItemType.ROLE).canonicalIdentifier("CORE_SYSTEM:USER")
                        .scopeId("platform").status(ItemStatus.PENDING).build()));

        assertEquals(RequestStatus.PROVISIONING_BLOCKED, service.submit(7L, 0L, actor).status());
        verify(tasks, never()).save(any());
        verify(outbox).save(any());
    }
}
