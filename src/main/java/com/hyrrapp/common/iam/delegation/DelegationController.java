package com.hyrrapp.common.iam.delegation;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import static com.hyrrapp.common.iam.delegation.DelegationModels.*;

@RestController
@RequestMapping("/api/v1/iam/delegations")
@RequiredArgsConstructor
public class DelegationController {
    private final DelegationService service;
    @PostMapping public ResponseEntity<ApiResponse<DelegationResponse>> create(@Valid @RequestBody CreateRequest request, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Delegation draft created", service.create(request, actor))); }
    @PostMapping("/{id}/submit") public ResponseEntity<ApiResponse<DelegationResponse>> submit(@PathVariable long id, @Valid @RequestBody TransitionRequest request, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Delegation submitted", service.submit(id, request, actor))); }
    @PostMapping("/{id}/approve") public ResponseEntity<ApiResponse<DelegationResponse>> approve(@PathVariable long id, @Valid @RequestBody TransitionRequest request, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Delegation approval recorded", service.approve(id, request, actor))); }
    @PostMapping("/{id}/accept") public ResponseEntity<ApiResponse<DelegationResponse>> accept(@PathVariable long id, @Valid @RequestBody TransitionRequest request, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Delegation accepted", service.accept(id, request, actor))); }
    /**
     * Retained for contract compatibility.  Policy V1.0.0 deliberately denies this
     * command; it must never report an activation that the authorization pipeline
     * has not granted.
     */
    @PostMapping("/{id}/activate") public ResponseEntity<ApiResponse<DelegationResponse>> activate(@PathVariable long id, @Valid @RequestBody TransitionRequest request, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Delegation activation evaluated", service.activate(id, request, actor))); }
    @PostMapping("/{id}/cancel") public ResponseEntity<ApiResponse<DelegationResponse>> cancel(@PathVariable long id, @Valid @RequestBody TransitionRequest request, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Delegation cancelled", service.cancel(id, request, actor))); }
    @PostMapping("/{id}/suspend") public ResponseEntity<ApiResponse<DelegationResponse>> suspend(@PathVariable long id, @Valid @RequestBody TransitionRequest request, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Delegation suspended", service.suspend(id, request, actor))); }
    @PostMapping("/{id}/revoke") public ResponseEntity<ApiResponse<DelegationResponse>> revoke(@PathVariable long id, @Valid @RequestBody TransitionRequest request, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Delegation revoked", service.revoke(id, request, actor))); }
    @PostMapping("/{id}/relinquish") public ResponseEntity<ApiResponse<DelegationResponse>> relinquish(@PathVariable long id, @Valid @RequestBody TransitionRequest request, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Delegation relinquished", service.relinquish(id, request, actor))); }
    @GetMapping("/{id}") public ResponseEntity<ApiResponse<DelegationResponse>> detail(@PathVariable long id, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success(service.detail(id, actor))); }
    @GetMapping("/{id}/evaluate") public ResponseEntity<ApiResponse<Evaluation>> evaluate(@PathVariable long id, @RequestParam String permission, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success(service.evaluate(id, permission, actor))); }
}
