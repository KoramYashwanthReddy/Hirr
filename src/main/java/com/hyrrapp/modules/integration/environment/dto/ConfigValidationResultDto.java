package com.hyrrapp.modules.integration.environment.dto;

import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import com.hyrrapp.modules.integration.environment.model.ValidationFinding;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfigValidationResultDto {
    private Long configId;
    private Long environmentId;
    private Long instanceId;
    private ConfigValidationStatus result;
    private String summary;
    @Builder.Default
    private List<ValidationFinding> findings = new ArrayList<>();
    private LocalDateTime validatedAt;
    private String validatedBy;
}
