package com.hyrrapp.modules.integration.apikey.dto;

import com.hyrrapp.modules.integration.apikey.model.ApiKeyScopePermission;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateApiKeyRequest {

    @NotBlank(message = "API key name is required")
    @Size(max = 150, message = "Name must not exceed 150 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @NotNull(message = "Ownership scope is required")
    private IntegrationScope ownershipScope;

    private Long companyId;

    @NotEmpty(message = "At least one scope permission is required")
    private Set<ApiKeyScopePermission> scopes;

    private String environment;

    @Min(1)
    @Max(1000)
    private Integer rateLimitPerMinute;

    private LocalDateTime expiresAt;
}
