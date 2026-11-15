package com.hyrrapp.modules.support.deployment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfrastructureDependencyDto {
    private String name;
    private String serviceIdentifier;
    private String image;
    private int defaultPort;
    private String persistenceVolume;
    private String healthCheckCommand;
    private String role;
}

