package com.hyrrapp.common.iam.company;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static com.hyrrapp.common.iam.company.IamCompanyModels.*;

@Service
@RequiredArgsConstructor
public class IamCompanyOrgGovernanceService {

    private final IamCompanySecurityService securityService;
    private final IamM54OrgUnitRepository orgUnitRepository;
    private final IamM54OrgUnitMemberRepository orgUnitMemberRepository;
    private final CompanyMemberRepository companyMemberRepository;

    @Transactional(readOnly = true)
    public List<OrgUnitItem> listOrgUnits(Long tenantId, UserPrincipal actor) {
        securityService.requireCompanyRead(tenantId, actor);
        return orgUnitRepository.findByTenantIdOrderByIdAsc(tenantId).stream()
                .map(u -> new OrgUnitItem(
                        u.getId(),
                        u.getTenantId(),
                        u.getParentUnitId(),
                        u.getUnitType(),
                        u.getUnitCode(),
                        u.getName(),
                        u.getDescription(),
                        u.getStatus(),
                        orgUnitMemberRepository.countByOrgUnitIdAndStatus(u.getId(), "ACTIVE"),
                        u.getVersion()
                ))
                .toList();
    }

    @Transactional
    public OrgUnitItem createOrgUnit(Long tenantId, CreateOrgUnitPayload payload, UserPrincipal actor) {
        securityService.revalidateForCompanyMutation(tenantId, actor, false);
        if (payload.parentUnitId() != null) {
            IamM54OrgUnitEntity parent = orgUnitRepository.findById(payload.parentUnitId())
                    .orElseThrow(() -> new BadRequestException("Parent organizational unit not found"));
            if (!Objects.equals(parent.getTenantId(), tenantId)) {
                throw new AccessDeniedException("Cross-company organizational hierarchy parent is prohibited");
            }
        }

        IamM54OrgUnitEntity saved = orgUnitRepository.save(
                IamM54OrgUnitEntity.builder()
                        .tenantId(tenantId)
                        .parentUnitId(payload.parentUnitId())
                        .unitType(payload.unitType())
                        .unitCode(payload.unitCode().trim().toUpperCase(Locale.ROOT))
                        .name(payload.name().trim())
                        .description(payload.description() == null ? "" : payload.description().trim())
                        .status("ACTIVE")
                        .createdBy(actor.getId())
                        .build()
        );

        securityService.recordAudit(actor, tenantId, "ORG_UNIT_CREATED", "ORG_UNIT", saved.getUnitCode(), "SUCCESS", "Created " + saved.getUnitType(), payload.correlationId());
        return new OrgUnitItem(
                saved.getId(), saved.getTenantId(), saved.getParentUnitId(), saved.getUnitType(),
                saved.getUnitCode(), saved.getName(), saved.getDescription(), saved.getStatus(), 0L, saved.getVersion()
        );
    }

    @Transactional
    public OrgUnitItem reparentOrgUnit(Long tenantId, long unitId, Long newParentUnitId, String correlationId, UserPrincipal actor) {
        securityService.revalidateForCompanyMutation(tenantId, actor, false);
        IamM54OrgUnitEntity unit = orgUnitRepository.findById(unitId)
                .orElseThrow(() -> new BadRequestException("Organizational unit not found"));
        if (!Objects.equals(unit.getTenantId(), tenantId)) {
            throw new AccessDeniedException("Cross-company organizational unit modification denied");
        }
        if (newParentUnitId != null) {
            if (newParentUnitId == unitId) {
                throw new BadRequestException("Circular self-parent organizational hierarchy is prohibited");
            }
            IamM54OrgUnitEntity parent = orgUnitRepository.findById(newParentUnitId)
                    .orElseThrow(() -> new BadRequestException("Parent organizational unit not found"));
            if (!Objects.equals(parent.getTenantId(), tenantId)) {
                throw new AccessDeniedException("Cross-company organizational hierarchy parent is prohibited");
            }
            if (wouldCreateCycle(tenantId, unitId, newParentUnitId)) {
                throw new BadRequestException("Proposed organizational hierarchy change introduces a circular dependency");
            }
        }

        unit.setParentUnitId(newParentUnitId);
        IamM54OrgUnitEntity saved = orgUnitRepository.save(unit);
        securityService.recordAudit(actor, tenantId, "ORG_UNIT_REPARENTED", "ORG_UNIT", saved.getUnitCode(), "SUCCESS", "Updated parent to " + newParentUnitId, correlationId);
        return new OrgUnitItem(
                saved.getId(), saved.getTenantId(), saved.getParentUnitId(), saved.getUnitType(),
                saved.getUnitCode(), saved.getName(), saved.getDescription(), saved.getStatus(),
                orgUnitMemberRepository.countByOrgUnitIdAndStatus(saved.getId(), "ACTIVE"), saved.getVersion()
        );
    }

    @Transactional(readOnly = true)
    public List<OrgUnitMemberItem> listUnitMembers(Long tenantId, long unitId, UserPrincipal actor) {
        securityService.requireCompanyRead(tenantId, actor);
        IamM54OrgUnitEntity unit = orgUnitRepository.findById(unitId)
                .orElseThrow(() -> new BadRequestException("Organizational unit not found"));
        if (!Objects.equals(unit.getTenantId(), tenantId)) {
            throw new AccessDeniedException("Cross-company organizational unit access denied");
        }
        return orgUnitMemberRepository.findByOrgUnitIdOrderByIdAsc(unitId).stream()
                .map(m -> new OrgUnitMemberItem(
                        m.getId(),
                        m.getOrgUnitId(),
                        m.getPrincipalId(),
                        securityService.maskActorId(m.getPrincipalId()),
                        "***",
                        m.getOrgRole(),
                        m.getStatus()
                ))
                .toList();
    }

    @Transactional
    public OrgUnitMemberItem assignMember(Long tenantId, long unitId, AssignOrgMemberPayload payload, UserPrincipal actor) {
        securityService.revalidateForCompanyMutation(tenantId, actor, false);
        IamM54OrgUnitEntity unit = orgUnitRepository.findById(unitId)
                .orElseThrow(() -> new BadRequestException("Organizational unit not found"));
        if (!Objects.equals(unit.getTenantId(), tenantId)) {
            throw new AccessDeniedException("Cross-company organizational assignment denied");
        }
        companyMemberRepository.findByCompanyIdAndUserId(tenantId, payload.principalId())
                .orElseThrow(() -> new AccessDeniedException("Principal must hold company membership before organizational assignment"));

        IamM54OrgUnitMemberEntity member = orgUnitMemberRepository.findByOrgUnitIdAndPrincipalId(unitId, payload.principalId())
                .orElseGet(() -> IamM54OrgUnitMemberEntity.builder()
                        .orgUnitId(unitId)
                        .tenantId(tenantId)
                        .principalId(payload.principalId())
                        .assignedBy(actor.getId())
                        .build());
        member.setOrgRole(payload.orgRole().trim().toUpperCase(Locale.ROOT));
        member.setStatus("ACTIVE");
        IamM54OrgUnitMemberEntity saved = orgUnitMemberRepository.save(member);

        securityService.recordAudit(actor, tenantId, "ORG_MEMBER_ASSIGNED", "ORG_UNIT", unit.getUnitCode(), "SUCCESS", "Assigned principal " + payload.principalId(), payload.correlationId());
        return new OrgUnitMemberItem(saved.getId(), saved.getOrgUnitId(), saved.getPrincipalId(), securityService.maskActorId(saved.getPrincipalId()), "***", saved.getOrgRole(), saved.getStatus());
    }

    @Transactional
    public OrgUnitMemberItem transferMember(Long tenantId, TransferOrgMemberPayload payload, UserPrincipal actor) {
        securityService.revalidateForCompanyMutation(tenantId, actor, false);
        IamM54OrgUnitMemberEntity source = orgUnitMemberRepository.findByOrgUnitIdAndPrincipalId(payload.fromUnitId(), payload.principalId())
                .orElseThrow(() -> new BadRequestException("Source organizational membership not found"));
        if (!Objects.equals(source.getTenantId(), tenantId)) {
            throw new AccessDeniedException("Cross-company organizational transfer denied");
        }
        source.setStatus("REMOVED");
        orgUnitMemberRepository.save(source);
        return assignMember(tenantId, payload.toUnitId(), new AssignOrgMemberPayload(payload.principalId(), payload.orgRole(), payload.correlationId()), actor);
    }

    @Transactional(readOnly = true)
    public OrgComparisonResponse compareOrgUnits(Long tenantId, long leftUnitId, long rightUnitId, UserPrincipal actor) {
        securityService.requireCompanyRead(tenantId, actor);
        Set<Long> leftIds = new TreeSet<>(orgUnitMemberRepository.findByOrgUnitIdOrderByIdAsc(leftUnitId).stream().map(IamM54OrgUnitMemberEntity::getPrincipalId).toList());
        Set<Long> rightIds = new TreeSet<>(orgUnitMemberRepository.findByOrgUnitIdOrderByIdAsc(rightUnitId).stream().map(IamM54OrgUnitMemberEntity::getPrincipalId).toList());
        List<Long> shared = leftIds.stream().filter(rightIds::contains).toList();
        List<Long> onlyLeft = leftIds.stream().filter(id -> !rightIds.contains(id)).toList();
        List<Long> onlyRight = rightIds.stream().filter(id -> !leftIds.contains(id)).toList();
        return new OrgComparisonResponse(leftUnitId, rightUnitId, shared, onlyLeft, onlyRight);
    }

    private boolean wouldCreateCycle(Long tenantId, long unitId, long candidateParentId) {
        Map<Long, Long> parentById = new HashMap<>();
        for (IamM54OrgUnitEntity u : orgUnitRepository.findByTenantIdOrderByIdAsc(tenantId)) {
            if (u.getParentUnitId() != null) {
                parentById.put(u.getId(), u.getParentUnitId());
            }
        }
        Long cursor = candidateParentId;
        Set<Long> visited = new HashSet<>();
        while (cursor != null) {
            if (cursor == unitId) {
                return true;
            }
            if (!visited.add(cursor)) {
                return true;
            }
            cursor = parentById.get(cursor);
        }
        return false;
    }
}
