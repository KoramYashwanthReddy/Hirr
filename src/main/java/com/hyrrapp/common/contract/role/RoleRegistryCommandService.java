package com.hyrrapp.common.contract.role;

import com.hyrrapp.common.audit.dto.RecordAuditEventRequest;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

/** Governed metadata, lifecycle, and legacy-map commands; none changes effective role assignment. */
@Service
@RequiredArgsConstructor
public class RoleRegistryCommandService {
    private static final Set<String> LIFECYCLES = Set.of("DRAFT","REVIEWED","ACTIVE","SUSPENDED","DEPRECATED","RETIRED","ARCHIVED");
    private final JdbcTemplate jdbc; private final RoleRegistryMutationAuthority authority;
    private final TenantAuthorizationService tenants; private final EnterpriseAuditIntegrityService audit;
    public record Metadata(String description, String provenance, String reason, String correlationId) { }
    public record Mapping(String source, String legacyCode, String provenance, String reason, String correlationId) { }

    @Transactional
    public long updateMetadata(long roleId, long expectedVersion, Metadata command, UserPrincipal actor) {
        Map<String,Object> role = lockedRole(roleId); requireTenant(role, actor); require(command != null && text(command.description(),1000) && text(command.provenance(),500) && text(command.reason(),500) && text(command.correlationId(),120));
        authority.require(actor, (Long) role.get("tenant_id"), "UPDATE_METADATA", (Boolean) role.get("protected_role"));
        int changed=jdbc.update("UPDATE iam_canonical_roles SET description=?,provenance=?,modified_at=?,modified_by=?,version=version+1,current_revision=current_revision+1 WHERE id=? AND version=?", command.description(),command.provenance(),Instant.now(),actor.getId(),roleId,expectedVersion);
        if(changed!=1) throw new BadRequestException("Role is stale"); long revision=expectedVersion+2; snapshot(roleId,revision,actor,command.reason()); audit(actor,(Long)role.get("tenant_id"),"CANONICAL_ROLE_METADATA_UPDATED",roleId,command.reason()); return revision;
    }
    @Transactional
    public long transition(long roleId,long expectedVersion,String target,String reason,String correlationId,UserPrincipal actor) {
        Map<String,Object> role=lockedRole(roleId); requireTenant(role,actor); require(text(target,20)&&text(reason,500)&&text(correlationId,120)&&LIFECYCLES.contains(target));
        String current=(String)role.get("lifecycle"); if(!allowed(current,target)) throw new BadRequestException("Invalid role lifecycle transition");
        authority.require(actor,(Long)role.get("tenant_id"),"TRANSITION_LIFECYCLE",(Boolean)role.get("protected_role"));
        int changed=jdbc.update("UPDATE iam_canonical_roles SET lifecycle=?,modified_at=?,modified_by=?,version=version+1,current_revision=current_revision+1 WHERE id=? AND version=?",target,Instant.now(),actor.getId(),roleId,expectedVersion);
        if(changed!=1) throw new BadRequestException("Role is stale"); long revision=expectedVersion+2; snapshot(roleId,revision,actor,reason); audit(actor,(Long)role.get("tenant_id"),"CANONICAL_ROLE_LIFECYCLE_CHANGED",roleId,reason); return revision;
    }
    @Transactional
    public long proposeMapping(long roleId, Mapping command, UserPrincipal actor) {
        Map<String,Object> role=lockedRole(roleId); requireTenant(role,actor); require(command!=null&&text(command.source(),160)&&text(command.legacyCode(),160)&&text(command.provenance(),500)&&text(command.reason(),500)&&text(command.correlationId(),120));
        authority.require(actor,(Long)role.get("tenant_id"),"MANAGE_MAPPING",(Boolean)role.get("protected_role"));
        Long id=jdbc.queryForObject("INSERT INTO iam_legacy_role_mappings(role_id,tenant_id,source,legacy_code,provenance,verification_state,lifecycle) VALUES (?,?,?,?,?,'UNVERIFIED','PROPOSED') RETURNING id",Long.class,roleId,role.get("tenant_id"),command.source(),command.legacyCode(),command.provenance());
        if(id==null) throw new IllegalStateException("Mapping persistence failed"); audit(actor,(Long)role.get("tenant_id"),"LEGACY_ROLE_MAPPING_PROPOSED",id,command.reason()); return id;
    }
    private Map<String,Object> lockedRole(long roleId) { var rows=jdbc.queryForList("SELECT id,tenant_id,protected_role,lifecycle FROM iam_canonical_roles WHERE id=? FOR UPDATE",roleId); if(rows.size()!=1) throw new BadRequestException("Canonical role not found"); return rows.getFirst(); }
    private void requireTenant(Map<String,Object> role,UserPrincipal actor){ if(actor==null||actor.getId()==null)throw new AccessDeniedException("Authentication required"); Long tenant=(Long)role.get("tenant_id"); if(tenant!=null){if(!tenant.equals(TenantContextHolder.getTenantId()))throw new AccessDeniedException("Verified tenant context is required");tenants.validateTenantAccess(tenant,actor);} }
    private void snapshot(long id,long revision,UserPrincipal actor,String reason){jdbc.update("INSERT INTO iam_canonical_role_versions(role_id,revision,snapshot,actor_id,reason,created_at) SELECT id,?,row_to_json(r)::text,?,?,? FROM iam_canonical_roles r WHERE id=?",revision,actor.getId(),reason,Instant.now(),id);}
    private boolean allowed(String from,String to){return switch(from){case "DRAFT"->Set.of("REVIEWED","ARCHIVED").contains(to);case "REVIEWED"->Set.of("ACTIVE","DRAFT","ARCHIVED").contains(to);case "ACTIVE"->Set.of("SUSPENDED","DEPRECATED").contains(to);case "SUSPENDED"->Set.of("ACTIVE","DEPRECATED","RETIRED").contains(to);case "DEPRECATED"->Set.of("RETIRED","ARCHIVED").contains(to);case "RETIRED"->to.equals("ARCHIVED");default->false;};}
    private void require(boolean valid){if(!valid)throw new BadRequestException("Invalid role registry command");} private boolean text(String v,int max){return v!=null&&!v.isBlank()&&v.length()<=max;}
    private void audit(UserPrincipal actor,Long tenant,String event,long target,String reason){audit.recordEvent(RecordAuditEventRequest.builder().eventType(event).eventCategory("SECURITY").actorType("USER").actorId(actor.getId().toString()).companyId(tenant).targetResourceType("ROLE_REGISTRY").targetResourceId(Long.toString(target)).action(event).outcome("SUCCESS").reason(reason).sourceComponent("ROLE_REGISTRY").metadata(Map.of()).eventTimestamp(Instant.now()).build(),actor.getUsername(),actor.getRole()==null?"UNKNOWN":actor.getRole().name());}
}
