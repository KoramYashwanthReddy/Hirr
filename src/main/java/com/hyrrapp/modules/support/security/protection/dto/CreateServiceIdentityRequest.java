package com.hyrrapp.modules.support.security.protection.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateServiceIdentityRequest {

    @NotBlank(message = "Service code cannot be blank")
    private String serviceCode;

    @NotBlank(message = "Service name cannot be blank")
    private String serviceName;

    private Long companyId;

    @NotBlank(message = "Allowed scopes cannot be blank")
    private String allowedScopes;

    @Builder.Default
    private Integer rateLimitRpm = 120;
}

