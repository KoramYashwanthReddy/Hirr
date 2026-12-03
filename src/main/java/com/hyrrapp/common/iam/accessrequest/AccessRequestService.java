package com.hyrrapp.common.iam.accessrequest;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.*;
import java.util.*;

import static com.hyrrapp.common.iam.accessrequest.AccessRequestModels.*;

/**
 * The module's state machine.  It intentionally stops before provisioning: the
 * canonical GrantAuthorityService is currently fail-closed, so no request or
 * approval can become a back door for direct role/permission assignment.
 */
@Service
@RequiredArgsConstructor
public class AccessRequestService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final Duration APPROVAL_DUE = Duration.ofDays(7);
    private final AccessRequestRepository requests;
    private final AccessRequestItemRepository items;
    private final ApprovalTaskRepository tasks;
    private final RoleRegistryService roles;
    private final PermissionRegistryService permissions;
    private final CompanyMemberRepository members;
    private final TenantAuthorizationService tenants;
    private final ProcessingOutboxEventRepository outbox;

    @Transactional(readOnly = true)
    public List<CatalogItem> catalog(ScopeType scopeType) {
        boolean roleActivation = roles.policy().productionActivationEnabled();
        boolean permissionActivation = permissions.policy().productionActivationEnabled();
        List<CatalogItem> result = new ArrayList<>();
        for (RoleRegistryDtos.RoleDefinition role : roles.definitions()) {
            if (matchesRoleScope(role, scopeType)) result.add(new CatalogItem(ItemType.ROLE, role.canonicalId(), role.code(), scopeType,
                    false, roleActivation ? "ROLE_REQUESTABILITY_NOT_CONFIGURED" : "CANONICAL_ROLE_AUTHORITY_UNAVAILABLE"));
        }
        for (PermissionRegistryModels.PermissionDefinition permission : permissions.definitions()) {
            if (matchesPermissionScope(permission, scopeType)) result.add(new CatalogItem(ItemType.PERMISSION, permission.canonicalId(), permission.key(), scopeType,
                    permissionActivation && permission.assignable() && permission.grantable(), permissionActivation ? "PERMISSION_NOT_ASSIGNABLE" : "CANONICAL_PERMISSION_AUTHORITY_UNAVAILABLE"));
        }
        return List.copyOf(result);
    }

    @Transactional
    public AccessRequestResponse createDraft(CreateDraftRequest input, UserPrincipal actor) {
        requireTrusted(actor);
        validateTenantAndBeneficiary(input.scopeType(), input.tenantId(), input.beneficiaryId(), actor, true);
        validateItems(input.items(), input.scopeType());
        AccessRequestEntity request = AccessRequestEntity.builder().tenantId(input.tenantId()).requesterId(actor.getId())
                .beneficiaryId(input.beneficiaryId()).scopeType(input.scopeType()).status(RequestStatus.DRAFT)
                .justification(input.justification().trim()).requestDigest(digest(input, actor.getId())).build();
        request = requests.save(request);
        saveItems(request.getId(), input.items());
        event("iam.access-request.drafted", request, actor.getId());
        return response(request);
    }

    @Transactional
    public AccessRequestResponse updateDraft(long id, UpdateDraftRequest input, UserPrincipal actor) {
        AccessRequestEntity request = ownedForUpdate(id, actor);
        requireState(request, RequestStatus.DRAFT, RequestStatus.CHANGES_REQUESTED);
        version(request.getVersion(), input.expectedVersion());
        validateItems(input.items(), request.getScopeType());
        request.setJustification(input.justification().trim());
        request.setRequestDigest(digestInputs(input.items(), request));
        items.deleteByRequestId(request.getId());
        saveItems(request.getId(), input.items());
        event("iam.access-request.revised", request, actor.getId());
        return response(request);
    }

    @Transactional
    public AccessRequestResponse submit(long id, long expectedVersion, UserPrincipal actor) {
        AccessRequestEntity request = ownedForUpdate(id, actor);
        requireState(request, RequestStatus.DRAFT, RequestStatus.CHANGES_REQUESTED);
        version(request.getVersion(), expectedVersion);
        validateTenantAndBeneficiary(request.getScopeType(), request.getTenantId(), request.getBeneficiaryId(), actor, false);
        List<AccessRequestItemEntity> requested = items.findByRequestIdOrderByIdAsc(id);
        if (requested.isEmpty()) throw new BadRequestException("An access request must contain at least one item");
        // Registry readiness alone does not establish an approved workflow or grant authority.
        // Keep this transition blocked until those authorities are integrated and verified.
        request.setStatus(RequestStatus.PROVISIONING_BLOCKED);
        event("iam.access-request.blocked", request, actor.getId());
        return response(request);
    }

    @Transactional
    public TemporalWindowResponse setTemporalWindow(long id, TemporalWindowRequest input, UserPrincipal actor) {
        AccessRequestEntity request = ownedForUpdate(id, actor);
        requireState(request, RequestStatus.DRAFT, RequestStatus.CHANGES_REQUESTED);
        version(request.getVersion(), input.expectedVersion());
        if (input.validFrom() == null || input.validUntil() == null || !input.validUntil().isAfter(input.validFrom())
                || !input.validUntil().isAfter(Instant.now())) throw new BadRequestException("A future-ending validity interval is required");
        request.setValidFrom(input.validFrom());
        request.setValidUntil(input.validUntil());
        request.setRequestDigest(sha256(request.getRequestDigest() + "|TEMPORAL|" + input.validFrom() + "|" + input.validUntil()));
        event("iam.access-request.temporal-window-updated", request, actor.getId());
        requests.flush();
        return new TemporalWindowResponse(request.getId(), request.getValidFrom(), request.getValidUntil(), request.getRequestDigest(), request.getVersion());
    }

    @Transactional
    public AccessRequestResponse withdraw(long id, long expectedVersion, UserPrincipal actor) {
        AccessRequestEntity request = ownedForUpdate(id, actor);
        requireState(request, RequestStatus.DRAFT, RequestStatus.PENDING_APPROVAL, RequestStatus.CHANGES_REQUESTED, RequestStatus.PROVISIONING_BLOCKED);
        version(request.getVersion(), expectedVersion);
        request.setStatus(RequestStatus.WITHDRAWN);
        cancelTasks(request.getId());
        event("iam.access-request.withdrawn", request, actor.getId());
        return response(request);
    }

    @Transactional(readOnly = true)
    public PageResponse<AccessRequestResponse> mine(int page, int size, UserPrincipal actor) {
        requireTrusted(actor);
        Page<AccessRequestEntity> result = requests.findByRequesterIdOrderByCreatedAtDescIdDesc(actor.getId(), PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE)));
        return PageResponse.of(result, this::response);
    }

    @Transactional(readOnly = true)
    public AccessRequestResponse detail(long id, UserPrincipal actor) {
        AccessRequestEntity request = requests.findById(id).orElseThrow(() -> new BadRequestException("Access request was not found"));
        authorizeView(request, actor);
        return response(request);
    }

    @Transactional(readOnly = true)
    public PageResponse<ApprovalTaskResponse> inbox(int page, int size, UserPrincipal actor) {
        requireTrusted(actor);
        return PageResponse.of(tasks.findByApproverIdOrderByDueAtAscIdAsc(actor.getId(), PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE))), this::taskResponse);
    }

    @Transactional
    public ApprovalTaskResponse decide(long taskId, DecisionRequest input, UserPrincipal actor) {
        requireTrusted(actor);
        ApprovalTaskEntity task = tasks.findByIdForUpdate(taskId).orElseThrow(() -> new BadRequestException("Approval task was not found"));
        if (!actor.getId().equals(task.getApproverId())) throw new AccessDeniedException("Approval task is not assigned to this principal");
        if (task.getStatus() != TaskStatus.PENDING || !task.getDueAt().isAfter(Instant.now())) throw new BadRequestException("Approval task is not actionable");
        version(task.getVersion(), input.expectedVersion());
        AccessRequestEntity request = requests.findByIdForUpdate(task.getRequestId()).orElseThrow(() -> new BadRequestException("Access request was not found"));
        requireState(request, RequestStatus.PENDING_APPROVAL);
        if (request.getScopeType() != ScopeType.COMPANY || request.getTenantId() == null) {
            throw new AccessDeniedException("Approval authority is unavailable");
        }
        tenants.requireTenantRole(request.getTenantId(), actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        if (!request.getRequestDigest().equals(input.requestDigest()) || !task.getRequestDigest().equals(input.requestDigest())) throw new BadRequestException("Approval digest is stale");
        if (request.getRequesterId().equals(actor.getId()) || request.getBeneficiaryId().equals(actor.getId())) throw new AccessDeniedException("Self-approval is forbidden");
        task.setDecisionJustification(input.justification().trim()); task.setDecidedAt(Instant.now());
        switch (input.decision()) {
            case REJECT -> { task.setStatus(TaskStatus.REJECTED); request.setStatus(RequestStatus.REJECTED); request.setDecidedAt(Instant.now()); cancelTasks(request.getId()); }
            case REQUEST_CHANGES -> { task.setStatus(TaskStatus.CHANGES_REQUESTED); request.setStatus(RequestStatus.CHANGES_REQUESTED); cancelTasks(request.getId()); }
            case APPROVE -> { task.setStatus(TaskStatus.APPROVED); completeIfApproved(request); }
        }
        event("iam.access-request.approval-" + input.decision().name().toLowerCase(Locale.ROOT), request, actor.getId());
        return taskResponse(task);
    }

    private void completeIfApproved(AccessRequestEntity request) {
        List<ApprovalTaskEntity> requestTasks = tasks.findByRequestIdOrderByIdAsc(request.getId());
        if (requestTasks.isEmpty() || requestTasks.stream().anyMatch(t -> t.getStatus() != TaskStatus.APPROVED)) return;
        Set<Long> identities = new HashSet<>();
        if (requestTasks.stream().anyMatch(t -> !identities.add(t.getApproverId()))) throw new BadRequestException("Independent approval requires distinct approvers");
        request.setStatus(RequestStatus.PROVISIONING_BLOCKED);
        request.setDecidedAt(Instant.now());
    }

    private void createIndependentTasks(AccessRequestEntity request, UserPrincipal actor) {
        if (request.getScopeType() != ScopeType.COMPANY) throw new AccessDeniedException("Platform approval routing is unavailable until canonical policy activation");
        List<Long> approvers = members.findByCompanyIdAndStatus(request.getTenantId(), CompanyMemberStatus.ACTIVE).stream()
                .filter(m -> m.getRole() == CompanyRole.COMPANY_OWNER || m.getRole() == CompanyRole.COMPANY_ADMIN)
                .map(m -> m.getUserId()).filter(id -> !id.equals(request.getRequesterId()) && !id.equals(request.getBeneficiaryId())).distinct().toList();
        if (approvers.isEmpty()) throw new AccessDeniedException("No independent eligible company approver is available");
        for (Long approver : approvers) tasks.save(ApprovalTaskEntity.builder().requestId(request.getId()).approverId(approver).status(TaskStatus.PENDING)
                .requestDigest(request.getRequestDigest()).dueAt(Instant.now().plus(APPROVAL_DUE)).build());
    }

    private void validateItems(List<RequestItemInput> inputs, ScopeType scope) {
        Set<String> unique = new HashSet<>();
        for (RequestItemInput item : inputs) {
            String identifier = item.canonicalIdentifier().trim();
            if (!unique.add(item.itemType() + ":" + identifier + ":" + item.scopeId().trim())) throw new BadRequestException("Duplicate access request item");
            boolean known = item.itemType() == ItemType.ROLE
                    ? roles.definitions().stream().anyMatch(r -> r.canonicalId().equalsIgnoreCase(identifier) && matchesRoleScope(r, scope))
                    : permissions.definitions().stream().anyMatch(p -> p.canonicalId().equalsIgnoreCase(identifier) && matchesPermissionScope(p, scope));
            if (!known) throw new BadRequestException("Requested access item is not in the canonical catalog");
        }
    }

    private void validateTenantAndBeneficiary(ScopeType scope, Long tenantId, Long beneficiaryId, UserPrincipal actor, boolean onBehalfCheck) {
        if (scope == ScopeType.COMPANY) {
            if (tenantId == null) throw new BadRequestException("Company access requests require a tenant");
            tenants.validateTenantAccess(tenantId, actor);
            boolean beneficiaryActive = members.findByCompanyIdAndUserId(tenantId, beneficiaryId).filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).isPresent();
            if (!beneficiaryActive) throw new BadRequestException("Beneficiary must be an active member of the request tenant");
            if (onBehalfCheck && !beneficiaryId.equals(actor.getId())) tenants.requireTenantRole(tenantId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        } else if (tenantId != null || !globalAdmin(actor)) throw new AccessDeniedException("Platform access requests are restricted to platform administrators");
    }

    private AccessRequestEntity ownedForUpdate(long id, UserPrincipal actor) {
        requireTrusted(actor); AccessRequestEntity request = requests.findByIdForUpdate(id).orElseThrow(() -> new BadRequestException("Access request was not found"));
        if (!actor.getId().equals(request.getRequesterId())) throw new AccessDeniedException("Access request ownership is required"); return request;
    }
    private void authorizeView(AccessRequestEntity r, UserPrincipal actor) { requireTrusted(actor); if (actor.getId().equals(r.getRequesterId()) || actor.getId().equals(r.getBeneficiaryId())) return; if (r.getTenantId() != null) tenants.requireTenantRole(r.getTenantId(), actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN); else if (!globalAdmin(actor)) throw new AccessDeniedException("Access request visibility denied"); }
    private boolean matchesRoleScope(RoleRegistryDtos.RoleDefinition r, ScopeType s) { return s == ScopeType.COMPANY ? r.canonicalId().startsWith("COMPANY:") : r.canonicalId().startsWith("CORE_SYSTEM:"); }
    private boolean matchesPermissionScope(PermissionRegistryModels.PermissionDefinition p, ScopeType s) { return p.scopes().contains(s == ScopeType.COMPANY ? PermissionRegistryModels.ScopeType.COMPANY : PermissionRegistryModels.ScopeType.PLATFORM); }
    private void saveItems(Long id, List<RequestItemInput> inputs) { for (RequestItemInput input : inputs) items.save(AccessRequestItemEntity.builder().requestId(id).itemType(input.itemType()).canonicalIdentifier(input.canonicalIdentifier().trim()).scopeId(input.scopeId().trim()).status(ItemStatus.PENDING).build()); }
    private void cancelTasks(Long requestId) { tasks.findByRequestIdOrderByIdAsc(requestId).stream().filter(t -> t.getStatus() == TaskStatus.PENDING).forEach(t -> t.setStatus(TaskStatus.CANCELLED)); }
    private void requireState(AccessRequestEntity request, RequestStatus... states) { if (!Set.of(states).contains(request.getStatus())) throw new BadRequestException("Access request is not in an eligible state"); }
    private void version(long current, long expected) { if (current != expected) throw new BadRequestException("Access request version is stale; reload before retrying"); }
    private void requireTrusted(UserPrincipal actor) { if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked() || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()) throw new AccessDeniedException("Eligible trusted authentication is required"); }
    private boolean globalAdmin(UserPrincipal actor) { return actor.getRole() != null && Set.of(Role.ADMIN, Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN).contains(actor.getRole()); }
    private void event(String type, AccessRequestEntity request, long actorId) { outbox.save(ProcessingOutboxEventEntity.builder().eventId(UUID.randomUUID().toString()).eventType(type).aggregateType("IAM_ACCESS_REQUEST").aggregateId(request.getId().toString()).payloadJson("{\"requestId\":" + request.getId() + ",\"tenantId\":" + (request.getTenantId() == null ? "null" : request.getTenantId()) + ",\"actorId\":" + actorId + "}").build()); }
    private AccessRequestResponse response(AccessRequestEntity r) { return new AccessRequestResponse(r.getId(), r.getTenantId(), r.getRequesterId(), r.getBeneficiaryId(), r.getScopeType(), r.getStatus(), r.getJustification(), r.getRequestDigest(), r.getSubmittedAt(), r.getDecidedAt(), r.getVersion(), items.findByRequestIdOrderByIdAsc(r.getId()).stream().map(i -> new RequestItemResponse(i.getId(), i.getItemType(), i.getCanonicalIdentifier(), i.getScopeId(), i.getStatus())).toList()); }
    private ApprovalTaskResponse taskResponse(ApprovalTaskEntity t) { return new ApprovalTaskResponse(t.getId(), t.getRequestId(), t.getApproverId(), t.getStatus(), t.getRequestDigest(), t.getDueAt(), t.getDecidedAt(), t.getVersion()); }
    private String digest(CreateDraftRequest input, long requester) { return sha256(requester + "|" + input.beneficiaryId() + "|" + input.scopeType() + "|" + input.tenantId() + "|" + input.justification() + "|" + input.items()); }
    private String digest(List<AccessRequestItemEntity> value, AccessRequestEntity r) { return sha256(r.getRequesterId() + "|" + r.getBeneficiaryId() + "|" + r.getScopeType() + "|" + r.getTenantId() + "|" + r.getJustification() + "|" + value); }
    private String digestInputs(List<RequestItemInput> value, AccessRequestEntity r) { return sha256(r.getRequesterId() + "|" + r.getBeneficiaryId() + "|" + r.getScopeType() + "|" + r.getTenantId() + "|" + r.getJustification() + "|" + value + "|" + r.getValidFrom() + "|" + r.getValidUntil()); }
    private String sha256(String value) { try { byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)); return HexFormat.of().formatHex(bytes); } catch (NoSuchAlgorithmException ex) { throw new IllegalStateException("SHA-256 is unavailable", ex); } }
}
