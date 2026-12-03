package com.hyrrapp.common.contract.rolehierarchy;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Instant;
import java.util.List;

public final class RoleHierarchyModels {
    private RoleHierarchyModels() { }

    public enum DefinitionStatus { DRAFT, PUBLISHED, RETIRED }
    public enum RelationshipType { PERMISSION_INHERITANCE, ROLE_COMPOSITION }

    public record CreateDefinitionRequest(@Positive Long tenantId, @NotBlank String name) { }

    public record AddRelationshipRequest(
            @NotBlank String inheritingRole,
            @NotBlank String inheritedRole,
            @NotNull RelationshipType relationshipType,
            String scope) { }

    public record DefinitionResponse(
            Long id, Long tenantId, String name, long version, DefinitionStatus status,
            Instant createdAt, Instant publishedAt, List<RelationshipResponse> relationships) { }

    public record RelationshipResponse(
            Long id, String inheritingRole, String inheritedRole,
            RelationshipType relationshipType, String scope, String provenance) { }

    public record ValidationResponse(boolean valid, List<String> errors) { }

    public record ResolutionResponse(
            String requestedRole, List<String> reachableRoles,
            List<List<String>> paths, long hierarchyVersion) { }
}
