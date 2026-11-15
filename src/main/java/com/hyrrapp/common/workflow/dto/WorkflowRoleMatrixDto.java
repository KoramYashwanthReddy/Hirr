package com.hyrrapp.common.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowRoleMatrixDto {
    private Long id;
    private String roleName;
    private String category;
    private String description;
    private List<String> permittedActions;
    private List<String> restrictedActions;
    private String tenantScope;
    private OffsetDateTime createdAt;
}

