package com.hyrrapp.common.contract.role;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/role-registry")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class RoleRegistryController {
    private final RoleRegistryService service;
    private final RoleRegistryGovernanceService governance;
    private final RoleRegistryCommandService commands;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<RoleRegistryDtos.Policy>> policy() { return ResponseEntity.ok(ApiResponse.success("Role registry policy retrieved", service.policy())); }

    @GetMapping("/definitions")
    public ResponseEntity<ApiResponse<List<RoleRegistryDtos.RoleDefinition>>> definitions() { return ResponseEntity.ok(ApiResponse.success("Role definitions retrieved", service.definitions())); }

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<RoleRegistryDtos.Readiness>> readiness() { return ResponseEntity.ok(ApiResponse.success("Role registry readiness retrieved", service.readiness())); }

    @GetMapping("/mapping-validation")
    public ResponseEntity<ApiResponse<RoleRegistryDtos.MappingValidation>> validateMapping(
            @RequestParam String source, @RequestParam String legacyCode, @RequestParam String canonicalId) {
        return ResponseEntity.ok(ApiResponse.success("Diagnostic mapping validation completed", service.validateLegacyMapping(source, legacyCode, canonicalId)));
    }

    @GetMapping("/definitions/{roleId}/versions")
    public ResponseEntity<ApiResponse<PageResponse<RoleRegistryDtos.RoleVersion>>> versions(
            @PathVariable long roleId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Role version history retrieved",
                PageResponse.of(service.versions(roleId, page, size, actor))));
    }

    @PostMapping("/definitions")
    public ResponseEntity<ApiResponse<RoleRegistryGovernanceService.CreatedRole>> create(
            @Valid @RequestBody CreateRoleRequest request, @AuthenticationPrincipal UserPrincipal actor) {
        var result = governance.createDraft(new RoleRegistryGovernanceService.CreateDraft(request.namespace(), request.code(), request.tenantId(), request.classification(), request.owner(), request.provenance(), request.description(), request.protectedRole(), request.reason(), request.correlationId()), actor);
        return ResponseEntity.ok(ApiResponse.success("Governed role draft created", result));
    }

    @PostMapping("/definitions/{roleId}/metadata")
    public ResponseEntity<ApiResponse<RoleRegistryDtos.CommandResult>> metadata(@PathVariable long roleId, @Valid @RequestBody MetadataRequest request, @AuthenticationPrincipal UserPrincipal actor) {
        long revision = commands.updateMetadata(roleId, request.expectedVersion(), new RoleRegistryCommandService.Metadata(request.description(), request.provenance(), request.reason(), request.correlationId()), actor);
        return ResponseEntity.ok(ApiResponse.success("Governed metadata updated", new RoleRegistryDtos.CommandResult(roleId, revision, "UPDATED")));
    }

    @PostMapping("/definitions/{roleId}/lifecycle")
    public ResponseEntity<ApiResponse<RoleRegistryDtos.CommandResult>> lifecycle(@PathVariable long roleId, @Valid @RequestBody LifecycleRequest request, @AuthenticationPrincipal UserPrincipal actor) {
        long revision = commands.transition(roleId, request.expectedVersion(), request.lifecycle(), request.reason(), request.correlationId(), actor);
        return ResponseEntity.ok(ApiResponse.success("Governed role lifecycle changed", new RoleRegistryDtos.CommandResult(roleId, revision, request.lifecycle())));
    }

    public record CreateRoleRequest(@NotBlank String namespace, @NotBlank String code, Long tenantId, @NotBlank String classification, @NotBlank String owner, @NotBlank String provenance, @NotBlank String description, boolean protectedRole, @NotBlank String reason, @NotBlank String correlationId) { }
    public record MetadataRequest(long expectedVersion, @NotBlank String description, @NotBlank String provenance, @NotBlank String reason, @NotBlank String correlationId) { }
    public record LifecycleRequest(long expectedVersion, @NotBlank String lifecycle, @NotBlank String reason, @NotBlank String correlationId) { }
}
