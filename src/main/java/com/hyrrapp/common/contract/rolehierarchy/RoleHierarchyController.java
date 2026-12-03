package com.hyrrapp.common.contract.rolehierarchy;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import static com.hyrrapp.common.contract.rolehierarchy.RoleHierarchyModels.*;

@RestController
@RequestMapping("/api/v1/role-hierarchies")
@RequiredArgsConstructor
public class RoleHierarchyController {
    private final RoleHierarchyService service;

    @PostMapping
    public ResponseEntity<ApiResponse<DefinitionResponse>> create(@Valid @RequestBody CreateDefinitionRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Role hierarchy draft created", service.create(request, principal)));
    }

    @PostMapping("/{definitionId}/relationships")
    public ResponseEntity<ApiResponse<DefinitionResponse>> addRelationship(@PathVariable long definitionId, @Valid @RequestBody AddRelationshipRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Role hierarchy relationship added", service.addRelationship(definitionId, request, principal)));
    }

    @PostMapping("/{definitionId}/validate")
    public ResponseEntity<ApiResponse<ValidationResponse>> validate(@PathVariable long definitionId, @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Role hierarchy validation completed", service.validate(definitionId, principal)));
    }

    @PostMapping("/{definitionId}/publish")
    public ResponseEntity<ApiResponse<DefinitionResponse>> publish(@PathVariable long definitionId, @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Role hierarchy published", service.publish(definitionId, principal)));
    }

    @GetMapping("/resolution")
    public ResponseEntity<ApiResponse<ResolutionResponse>> resolve(@RequestParam long tenantId, @RequestParam String role, @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Role hierarchy resolution completed", service.resolve(tenantId, role, principal)));
    }
}
