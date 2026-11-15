package com.hyrrapp.modules.support.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArchitectureOverviewDto {

    private List<ServiceNodeDto> existingVerifiedComponents;
    private List<ServiceNodeDto> proposedSupportDomains;
    private List<IntegrationEdgeDto> dependencyEdges;
    private List<DataOwnershipBoundaryDto> dataOwnershipBoundaries;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ServiceNodeDto {
        private String id;
        private String name;
        private String boundedContext;
        private String deploymentShape; // MODULAR_MONOLITH, CANDIDATE_MICROSERVICE, REACTOR_SERVICE
        private String status; // VERIFIED_EXISTING, PROPOSED
        private String description;
        private List<String> responsibilities;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class IntegrationEdgeDto {
        private String sourceId;
        private String targetId;
        private String interactionType; // SYNCHRONOUS_REST, ASYNC_EVENT, INTERNAL_SERVICE_CALL
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DataOwnershipBoundaryDto {
        private String domain;
        private String owningServiceOrModule;
        private List<String> ownedEntities;
        private String storageType;
    }
}

