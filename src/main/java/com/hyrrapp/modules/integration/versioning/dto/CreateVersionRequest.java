package com.hyrrapp.modules.integration.versioning.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateVersionRequest {

    @NotNull(message = "Instance ID is required")
    private Long instanceId;

    private Map<String, Object> configData;

    @Size(max = 150, message = "Credential reference must not exceed 150 characters")
    private String credentialReference;

    @Size(max = 1000, message = "Change summary must not exceed 1000 characters")
    private String changeSummary;

    private Long parentConfigId;
}
