package com.hyrrapp.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.company.dto.WorkspaceDtos.*;
import com.hyrrapp.company.entity.*;
import com.hyrrapp.company.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkspaceService {

    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyAuditEventRepository auditEventRepository;
    private final CompanyAccessGuard accessGuard;

    @Transactional
    public WorkspaceResponse createWorkspace(Long companyId, CreateWorkspaceRequest request, Long actorUserId) {
        accessGuard.enforceCompanyMembership(companyId, actorUserId, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);

        String slug = request.getSlug().trim().toLowerCase();
        if (workspaceRepository.existsByCompanyIdAndSlug(companyId, slug)) {
            throw new DuplicateResourceException("Workspace with slug '" + slug + "' already exists in this company");
        }

        Workspace workspace = Workspace.builder()
                .companyId(companyId)
                .name(request.getName().trim())
                .slug(slug)
                .description(request.getDescription())
                .status("ACTIVE")
                .isDefault(false)
                .maxMembers(request.getMaxMembers() != null ? request.getMaxMembers() : 50)
                .build();

        Workspace saved = workspaceRepository.save(workspace);

        // Assign creator as WORKSPACE_ADMIN
        WorkspaceMember member = WorkspaceMember.builder()
                .workspaceId(saved.getId())
                .companyId(companyId)
                .userId(actorUserId)
                .role(WorkspaceRole.WORKSPACE_ADMIN)
                .status("ACTIVE")
                .build();
        workspaceMemberRepository.save(member);

        auditEventRepository.save(CompanyAuditEvent.builder()
                .companyId(companyId)
                .workspaceId(saved.getId())
                .actorUserId(actorUserId)
                .action("WORKSPACE_CREATED")
                .details("Created workspace '" + saved.getName() + "' (slug: " + slug + ")")
                .build());

        log.info("Created Workspace ID: {} in Company ID: {} by User ID: {}", saved.getId(), companyId, actorUserId);
        return WorkspaceResponse.fromEntity(saved);
    }

    public List<WorkspaceResponse> listWorkspaces(Long companyId, Long actorUserId) {
        accessGuard.enforceCompanyMembership(companyId, actorUserId);
        return workspaceRepository.findAllByCompanyId(companyId).stream()
                .map(WorkspaceResponse::fromEntity)
                .collect(Collectors.toList());
    }

    public WorkspaceResponse getWorkspace(Long workspaceId, Long actorUserId) {
        Workspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Workspace not found: " + workspaceId));
        accessGuard.enforceCompanyMembership(workspace.getCompanyId(), actorUserId);
        return WorkspaceResponse.fromEntity(workspace);
    }

    @Transactional
    public WorkspaceResponse updateWorkspace(Long workspaceId, UpdateWorkspaceRequest request, Long actorUserId) {
        Workspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Workspace not found: " + workspaceId));
        accessGuard.enforceCompanyMembership(workspace.getCompanyId(), actorUserId, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);

        if (request.getName() != null) workspace.setName(request.getName().trim());
        if (request.getDescription() != null) workspace.setDescription(request.getDescription());
        if (request.getMaxMembers() != null) workspace.setMaxMembers(request.getMaxMembers());
        if (request.getStatus() != null) {
            String status = request.getStatus().toUpperCase();
            if (!List.of("ACTIVE", "SUSPENDED", "ARCHIVED").contains(status)) {
                throw new BadRequestException("Invalid workspace status: " + status);
            }
            workspace.setStatus(status);
        }

        Workspace updated = workspaceRepository.save(workspace);

        auditEventRepository.save(CompanyAuditEvent.builder()
                .companyId(workspace.getCompanyId())
                .workspaceId(workspaceId)
                .actorUserId(actorUserId)
                .action("WORKSPACE_UPDATED")
                .details("Updated workspace " + workspace.getName() + " (status: " + workspace.getStatus() + ")")
                .build());

        return WorkspaceResponse.fromEntity(updated);
    }

    @Transactional
    public WorkspaceMemberResponse addWorkspaceMember(Long workspaceId, AddWorkspaceMemberRequest request, Long actorUserId) {
        Workspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Workspace not found: " + workspaceId));
        accessGuard.enforceCompanyMembership(workspace.getCompanyId(), actorUserId, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);

        // Ensure user is an active member of the parent company
        if (!companyMemberRepository.existsByCompanyIdAndUserId(workspace.getCompanyId(), request.getUserId())) {
            throw new BadRequestException("User " + request.getUserId() + " must be a company member before joining a workspace");
        }

        if (workspaceMemberRepository.existsByWorkspaceIdAndUserId(workspaceId, request.getUserId())) {
            throw new DuplicateResourceException("User is already a member of this workspace");
        }

        WorkspaceMember member = WorkspaceMember.builder()
                .workspaceId(workspaceId)
                .companyId(workspace.getCompanyId())
                .userId(request.getUserId())
                .role(request.getRole())
                .status("ACTIVE")
                .build();

        WorkspaceMember saved = workspaceMemberRepository.save(member);

        auditEventRepository.save(CompanyAuditEvent.builder()
                .companyId(workspace.getCompanyId())
                .workspaceId(workspaceId)
                .actorUserId(actorUserId)
                .action("WORKSPACE_MEMBER_ADDED")
                .details("Added user " + request.getUserId() + " as role " + request.getRole() + " to workspace " + workspace.getName())
                .build());

        return WorkspaceMemberResponse.fromEntity(saved);
    }

    public List<WorkspaceMemberResponse> listWorkspaceMembers(Long workspaceId, Long actorUserId) {
        Workspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Workspace not found: " + workspaceId));
        accessGuard.enforceCompanyMembership(workspace.getCompanyId(), actorUserId);

        return workspaceMemberRepository.findAllByWorkspaceId(workspaceId).stream()
                .map(WorkspaceMemberResponse::fromEntity)
                .collect(Collectors.toList());
    }
}
