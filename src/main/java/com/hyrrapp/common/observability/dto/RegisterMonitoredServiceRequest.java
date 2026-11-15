package com.hyrrapp.common.observability.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegisterMonitoredServiceRequest {
    @NotBlank
    private String serviceId;
    @NotBlank
    private String serviceName;
    private String serviceType;
    private String environment;
    private String version;
}

