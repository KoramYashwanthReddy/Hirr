package com.hyrrapp.common.orchestration.dto;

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
public class CreateContainerServiceRequest {

    @NotBlank(message = "serviceId is required")
    private String serviceId;

    @NotBlank(message = "clusterId is required")
    private String clusterId;

    @NotBlank(message = "serviceName is required")
    private String serviceName;

    @NotBlank(message = "imageReference is required")
    private String imageReference;

    @NotBlank(message = "imageDigest is required")
    private String imageDigest;

    @NotBlank(message = "targetEnvironment is required")
    private String targetEnvironment;

    @NotNull(message = "containerPort is required")
    private Integer containerPort;

    private Integer hostPort;
    private String runAsUser;
    private String cpuLimit;
    private String memoryLimit;
    private Integer replicas;
    private String livenessProbePath;
    private String readinessProbePath;
}

