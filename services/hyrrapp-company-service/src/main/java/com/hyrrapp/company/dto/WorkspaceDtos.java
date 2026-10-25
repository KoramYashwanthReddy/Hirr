package com.hyrrapp.company.dto;

import com.hyrrapp.company.entity.Workspace;
import com.hyrrapp.company.entity.WorkspaceMember;
import com.hyrrapp.company.entity.WorkspaceRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

public class WorkspaceDtos {

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateWorkspaceRequest {
        @NotBlank(message = "Workspace name is required")
        private String name;

        @NotBlank(message = "Workspace slug is required")
        private String slug;

        private String description;
        private Integer maxMembers;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UpdateWorkspaceRequest {
        private String name;
        private String description;
        private String status;
        private Integer maxMembers;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WorkspaceResponse {
        private Long id;
        private Long companyId;
        private String name;
        private String slug;
        private String description;
        private String status;
        private Boolean isDefault;
        private Integer maxMembers;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        public static WorkspaceResponse fromEntity(Workspace workspace) {
            return WorkspaceResponse.builder()
                    .id(workspace.getId())
                    .companyId(workspace.getCompanyId())
                    .name(workspace.getName())
                    .slug(workspace.getSlug())
                    .description(workspace.getDescription())
                    .status(workspace.getStatus())
                    .isDefault(workspace.getIsDefault())
                    .maxMembers(workspace.getMaxMembers())
                    .createdAt(workspace.getCreatedAt())
                    .updatedAt(workspace.getUpdatedAt())
                    .build();
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WorkspaceMemberResponse {
        private Long id;
        private Long workspaceId;
        private Long companyId;
        private Long userId;
        private WorkspaceRole role;
        private String status;
        private LocalDateTime assignedAt;

        public static WorkspaceMemberResponse fromEntity(WorkspaceMember member) {
            return WorkspaceMemberResponse.builder()
                    .id(member.getId())
                    .workspaceId(member.getWorkspaceId())
                    .companyId(member.getCompanyId())
                    .userId(member.getUserId())
                    .role(member.getRole())
                    .status(member.getStatus())
                    .assignedAt(member.getAssignedAt())
                    .build();
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AddWorkspaceMemberRequest {
        @NotNull(message = "User ID is required")
        private Long userId;

        @NotNull(message = "Role is required")
        private WorkspaceRole role;
    }
}
