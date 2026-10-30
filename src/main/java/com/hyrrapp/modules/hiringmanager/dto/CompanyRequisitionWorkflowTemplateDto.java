package com.hyrrapp.modules.hiringmanager.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyRequisitionWorkflowTemplateDto {

    private Long id;
    private Long companyId;

    @NotBlank(message = "Template name is required")
    private String name;

    private String department;
    private Boolean isDefault;

    @NotBlank(message = "Stages JSON configuration is required")
    private String stagesJson;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;
}

