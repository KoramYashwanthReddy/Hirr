package com.hyrrapp.modules.integration.apikey.dto;

import com.hyrrapp.modules.integration.apikey.model.ApiKeyScopePermission;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateApiKeyRequest {

    @Size(max = 150, message = "Name must not exceed 150 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    private Set<ApiKeyScopePermission> scopes;

    @Min(1)
    @Max(1000)
    private Integer rateLimitPerMinute;

    private LocalDateTime expiresAt;
}
