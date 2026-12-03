package com.hyrrapp.common.iam.delegation;

import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;
import static com.hyrrapp.common.iam.delegation.DelegationModels.*;

@Service
@RequiredArgsConstructor
public class DelegationService {
    private final DelegationRepository delegations;
    private final DelegationPermissionRepository permissions;
    private final PermissionRegistryService permissionRegistry;
    private final TenantAuthorizationService tenants;
    private final CompanyMemberRepository members;
    private final ProcessingOutboxEventRepository outbox;
    private final DelegationAuthorityEvaluator evaluator = new DelegationAuthorityEvaluator();
    private static final int MAX_CHAIN_DEPTH = 8;

    @Transactional
    public DelegationResponse create(CreateRequest input, UserPrincipal actor) {
        trusted(actor); validateScope(input, actor); validatePermissions(input.permissions());
        if (actor.getId().equals(input.recipientId())) throw new BadRequestException("A delegator cannot delegate to themselves");
        DelegationEntity parent = input.parentDelegationId() == null ? null : parent(input.parentDelegationId(), input, actor);
        DelegationEntity delegation = delegations.save(DelegationEntity.builder().tenantId(input.tenantId()).delegatorId(actor.getId())
                .recipientId(input.recipientId()).parentDelegationId(input.parentDelegationId()).rootDelegationId(parent == null ? null : parent.getRootDelegationId())
                .scopeType(input.scopeType()).status(Status.DRAFT).justification(input.justification().trim()).expiresAt(input.expiresAt()).securityRevision(1).build());
        if (parent == null) { delegation.setRootDelegationId(delegation.getId()); }
        input.permissions().stream().map(this::canonicalPermission).distinct().forEach(permission -> permissions.save(DelegationPermissionEntity.builder().delegationId(delegation.getId()).canonicalPermission(permission).build()));
        event("IAM_DELEGATION_CREATED", delegation, actor.getId()); return response(delegation);
    }

    @Transactional
    public DelegationResponse submit(long id, TransitionRequest request, UserPrincipal actor) {
        DelegationEntity delegation = owned(id, actor); expected(delegation, request); state(delegation, Status.DRAFT);
        delegation.setStatus(Status.PENDING_APPROVAL); event("IAM_DELEGATION_SUBMITTED", delegation, actor.getId()); return response(delegation);
    }

    @Transactional
    public DelegationResponse approve(long id, TransitionRequest request, UserPrincipal actor) {
        trusted(actor); DelegationEntity delegation = locked(id); expected(delegation, request); state(delegation, Status.PENDING_APPROVAL);
        if (actor.getId().equals(delegation.getDelegatorId()) || actor.getId().equals(delegation.getRecipientId())) throw new AccessDeniedException("Self approval is forbidden");
        authorizeTenant(delegation, actor); delegation.setStatus(Status.APPROVED_GATED); event("IAM_DELEGATION_APPROVED_GATED", delegation, actor.getId()); return response(delegation);
    }

    @Transactional
    public DelegationResponse accept(long id, TransitionRequest request, UserPrincipal actor) {
        DelegationEntity delegation = locked(id); trusted(actor); expected(delegation, request); state(delegation, Status.APPROVED_GATED);
        if (!actor.getId().equals(delegation.getRecipientId())) throw new AccessDeniedException("Only the recipient may accept delegation");
        delegation.setStatus(Status.ACCEPTED_GATED); bump(delegation); event("IAM_DELEGATION_ACCEPTED", delegation, actor.getId()); return response(delegation);
    }

    @Transactional
    public DelegationResponse activate(long id, TransitionRequest request, UserPrincipal actor) {
        DelegationEntity delegation = locked(id); trusted(actor); expected(delegation, request); authorizeTenant(delegation, actor); state(delegation, Status.ACCEPTED_GATED);
        // This is intentionally unconditional.  A delegation record is workflow
        // evidence, never an alternative permission authority.  V1.0.0 has no
        // approved canonical delegation activation integration.
        event("IAM_DELEGATION_ACTIVATION_DENIED_BY_POLICY", delegation, actor.getId());
        throw new AccessDeniedException("Delegation activation is disabled by authorization policy V1.0.0");
    }

    @Transactional
    public DelegationResponse suspend(long id, TransitionRequest request, UserPrincipal actor) { return transition(id, request, actor, Status.SUSPENDED, "IAM_DELEGATION_SUSPENDED", true); }
    @Transactional
    public DelegationResponse cancel(long id, TransitionRequest request, UserPrincipal actor) {
        DelegationEntity delegation = owned(id, actor); expected(delegation, request);
        if (Set.of(Status.ACTIVE, Status.REVOKED, Status.RELINQUISHED, Status.EXPIRED, Status.INVALIDATED, Status.CANCELLED).contains(delegation.getStatus())) throw new BadRequestException("Delegation cannot be cancelled in its current state");
        delegation.setStatus(Status.CANCELLED); bump(delegation); cascade(delegation, actor.getId()); event("IAM_DELEGATION_CANCELLED", delegation, actor.getId()); return response(delegation);
    }
    @Transactional
    public DelegationResponse revoke(long id, TransitionRequest request, UserPrincipal actor) { return transition(id, request, actor, Status.REVOKED, "IAM_DELEGATION_REVOKED", true); }
    @Transactional
    public DelegationResponse relinquish(long id, TransitionRequest request, UserPrincipal actor) {
        DelegationEntity delegation = locked(id); trusted(actor); expected(delegation, request);
        if (!actor.getId().equals(delegation.getRecipientId())) throw new AccessDeniedException("Only the recipient may relinquish delegation");
        delegation.setStatus(Status.RELINQUISHED); bump(delegation); cascade(delegation, actor.getId()); event("IAM_DELEGATION_RELINQUISHED", delegation, actor.getId()); return response(delegation);
    }

    @Transactional(readOnly = true)
    public DelegationResponse detail(long id, UserPrincipal actor) { DelegationEntity delegation = locked(id); view(delegation, actor); return response(delegation); }

    @Transactional(readOnly = true)
    public Evaluation evaluate(long id, String permission, UserPrincipal actor) {
        DelegationEntity delegation = locked(id); view(delegation, actor);
        boolean present = permissions.findByDelegationIdOrderByCanonicalPermissionAsc(id).stream().anyMatch(p -> p.getCanonicalPermission().equals(canonicalPermission(permission)));
        return evaluator.evaluate(delegation, permissionRegistry.policy().productionActivationEnabled(), present);
    }

    private DelegationResponse transition(long id, TransitionRequest request, UserPrincipal actor, Status target, String eventType, boolean cascade) {
        DelegationEntity delegation = locked(id); trusted(actor); expected(delegation, request); authorizeTenant(delegation, actor);
        if (Set.of(Status.REVOKED, Status.RELINQUISHED, Status.EXPIRED, Status.INVALIDATED, Status.CANCELLED).contains(delegation.getStatus())) throw new BadRequestException("Delegation is terminal");
        delegation.setStatus(target); bump(delegation); if (cascade) cascade(delegation, actor.getId()); event(eventType, delegation, actor.getId()); return response(delegation);
    }

    private DelegationEntity parent(long parentId, CreateRequest input, UserPrincipal actor) {
        DelegationEntity parent = locked(parentId);
        if (!Objects.equals(parent.getRecipientId(), actor.getId()) || parent.getStatus() != Status.ACTIVE || !Objects.equals(parent.getTenantId(), input.tenantId()) || !parent.getExpiresAt().isAfter(input.expiresAt())) throw new AccessDeniedException("Parent delegation cannot support redelegation");
        if (chainDepth(parent) >= MAX_CHAIN_DEPTH) throw new BadRequestException("Delegation chain depth limit reached");
        Set<String> parentPermissions = permissions.findByDelegationIdOrderByCanonicalPermissionAsc(parent.getId()).stream().map(DelegationPermissionEntity::getCanonicalPermission).collect(java.util.stream.Collectors.toSet());
        Set<String> requestedPermissions = input.permissions().stream().map(this::canonicalPermission).collect(java.util.stream.Collectors.toSet());
        if (!parentPermissions.containsAll(requestedPermissions)) throw new AccessDeniedException("Re-delegation may not exceed parent permissions");
        return parent;
    }
    private int chainDepth(DelegationEntity delegation) {
        int depth = 1;
        Set<Long> visited = new HashSet<>();
        DelegationEntity cursor = delegation;
        while (cursor.getParentDelegationId() != null) {
            if (!visited.add(cursor.getId())) throw new BadRequestException("Circular delegation chain detected");
            cursor = locked(cursor.getParentDelegationId());
            if (++depth > MAX_CHAIN_DEPTH) return depth;
        }
        return depth;
    }
    private void validateScope(CreateRequest input, UserPrincipal actor) {
        if (input.scopeType() == ScopeType.COMPANY) {
            if (input.tenantId() == null) throw new BadRequestException("Company delegation requires a tenant");
            tenants.validateTenantAccess(input.tenantId(), actor);
            if (members.findByCompanyIdAndUserId(input.tenantId(), input.recipientId())
                    .filter(member -> member.getStatus() == CompanyMemberStatus.ACTIVE).isEmpty()) {
                throw new BadRequestException("Delegation recipient must be an active tenant member");
            }
        }
        else if (input.tenantId() != null || !admin(actor)) throw new AccessDeniedException("Platform delegation is restricted");
    }
    private void validatePermissions(List<String> supplied) {
        for (String item : supplied) {
            var definition = permissionDefinition(item);
            if (!definition.grantable() || !definition.assignable() || definition.status() != com.hyrrapp.common.contract.permission.PermissionRegistryModels.Status.REGISTERED) {
                throw new AccessDeniedException("Permission is not currently delegable by the canonical authority");
            }
        }
    }
    private String canonicalPermission(String permission) {
        return permissionDefinition(permission).key();
    }
    private com.hyrrapp.common.contract.permission.PermissionRegistryModels.PermissionDefinition permissionDefinition(String permission) { return permissionRegistry.definitions().stream().filter(p -> p.key().equalsIgnoreCase(permission.trim()) || p.canonicalId().equalsIgnoreCase(permission.trim())).findFirst().orElseThrow(() -> new BadRequestException("Unknown canonical permission")); }
    private DelegationEntity owned(long id, UserPrincipal actor) { trusted(actor); DelegationEntity d = locked(id); if (!actor.getId().equals(d.getDelegatorId())) throw new AccessDeniedException("Delegation ownership is required"); return d; }
    private DelegationEntity locked(long id) { return delegations.findByIdForUpdate(id).orElseThrow(() -> new BadRequestException("Delegation was not found")); }
    private void view(DelegationEntity d, UserPrincipal actor) { trusted(actor); if (actor.getId().equals(d.getDelegatorId()) || actor.getId().equals(d.getRecipientId())) return; authorizeTenant(d, actor); }
    private void authorizeTenant(DelegationEntity d, UserPrincipal actor) { if (d.getScopeType() == ScopeType.COMPANY) tenants.requireTenantRole(d.getTenantId(), actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN); else if (!admin(actor)) throw new AccessDeniedException("Platform delegation is restricted"); }
    private void cascade(DelegationEntity parent, long actorId) { for (DelegationEntity child : delegations.findByParentDelegationIdForUpdate(parent.getId())) { if (!Set.of(Status.REVOKED, Status.RELINQUISHED, Status.EXPIRED, Status.INVALIDATED, Status.CANCELLED).contains(child.getStatus())) { child.setStatus(Status.INVALIDATED); bump(child); event("IAM_DELEGATION_INVALIDATED", child, actorId); cascade(child, actorId); } } }
    private void state(DelegationEntity d, Status expected) { if (d.getStatus() != expected) throw new BadRequestException("Delegation is not in an eligible state"); }
    private void expected(DelegationEntity d, TransitionRequest r) { if (d.getVersion() != r.expectedVersion()) throw new BadRequestException("Delegation version is stale; reload before retrying"); }
    private void bump(DelegationEntity d) { d.setSecurityRevision(d.getSecurityRevision() + 1); }
    private void trusted(UserPrincipal actor) { if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked() || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()) throw new AccessDeniedException("Eligible trusted authentication is required"); }
    private boolean admin(UserPrincipal actor) { return actor.getRole() != null && Set.of(Role.ADMIN, Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN).contains(actor.getRole()); }
    private void event(String type, DelegationEntity d, long actorId) { outbox.save(ProcessingOutboxEventEntity.builder().eventId(UUID.randomUUID().toString()).eventType(type).aggregateType("IAM_DELEGATION").aggregateId(d.getId().toString()).payloadJson("{\"delegationId\":" + d.getId() + ",\"tenantId\":" + (d.getTenantId() == null ? "null" : d.getTenantId()) + ",\"actorId\":" + actorId + ",\"revision\":" + d.getSecurityRevision() + "}").build()); }
    private DelegationResponse response(DelegationEntity d) { return new DelegationResponse(d.getId(), d.getTenantId(), d.getDelegatorId(), d.getRecipientId(), d.getParentDelegationId(), d.getRootDelegationId(), d.getScopeType(), d.getStatus(), permissions.findByDelegationIdOrderByCanonicalPermissionAsc(d.getId()).stream().map(DelegationPermissionEntity::getCanonicalPermission).toList(), d.getExpiresAt(), d.getJustification(), d.getSecurityRevision(), d.getVersion(), evaluator.activationBlockers(permissionRegistry.policy().productionActivationEnabled(), false)); }
}
