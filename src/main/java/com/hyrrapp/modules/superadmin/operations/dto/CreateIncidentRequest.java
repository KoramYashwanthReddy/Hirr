package com.hyrrapp.modules.superadmin.operations.dto;

import com.hyrrapp.modules.superadmin.operations.enums.IncidentCategory;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentSeverity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateIncidentRequest {
    @NotBlank(message = "Title is mandatory")
    private String title;

    private String description;

    @NotNull(message = "Category is mandatory")
    private IncidentCategory category;

    @NotNull(message = "Severity is mandatory")
    private IncidentSeverity severity;

    private String affectedService;
    private Long tenantId;
    private String assignedTo;
    private String linkedAlertId;
    private String correlationId;
    private String traceId;
}

