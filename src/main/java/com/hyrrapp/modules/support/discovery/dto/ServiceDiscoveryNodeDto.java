package com.hyrrapp.modules.support.discovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceDiscoveryNodeDto {
    private String id;
    private String name;
    private String discoveryStrategy;
    private String environment;
    private String endpointAddress;
    private String healthEndpoint;
    private String authenticationRequirement;
    private String ownership;
    private String status;
    private String description;
}

