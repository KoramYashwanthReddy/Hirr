package com.hyrrapp.modules.integration.environment.dto;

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
public class CreateConfigRequest {

    @NotNull(message = "Instance ID is required")
    private Long instanceId;

    /**
     * Map of non-secret configuration parameters.
     */
    private Map<String, Object> configData;

    /**
     * Optional vault credential reference alias.
     */
    @Size(max = 150, message = "Credential reference cannot exceed 150 characters")
    private String credentialReference;

    /**
     * Optional revision note.
     */
    @Size(max = 500, message = "Change notes cannot exceed 500 characters")
    private String changeNotes;
}
