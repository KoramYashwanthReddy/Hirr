package com.hyrrapp.common.iam.accessrequest;

import com.hyrrapp.common.api.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.hyrrapp.common.iam.accessrequest.AccessRequestModels.*;

@RestController
@RequestMapping("/api/v1/iam")
@RequiredArgsConstructor
public class AccessRequestController {
    private final AccessRequestService service;
    @GetMapping("/access-catalog") public ResponseEntity<ApiResponse<List<CatalogItem>>> catalog(@RequestParam ScopeType scopeType) { return ResponseEntity.ok(ApiResponse.success("Access catalog retrieved", service.catalog(scopeType))); }
    @PostMapping("/access-requests") public ResponseEntity<ApiResponse<AccessRequestResponse>> create(@Valid @RequestBody CreateDraftRequest input, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Access request draft created", service.createDraft(input, actor))); }
    @PutMapping("/access-requests/{id}") public ResponseEntity<ApiResponse<AccessRequestResponse>> update(@PathVariable long id, @Valid @RequestBody UpdateDraftRequest input, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Access request draft updated", service.updateDraft(id, input, actor))); }
    @PutMapping("/access-requests/{id}/temporal-window") public ResponseEntity<ApiResponse<TemporalWindowResponse>> temporalWindow(@PathVariable long id, @Valid @RequestBody TemporalWindowRequest input, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Temporal window recorded", service.setTemporalWindow(id, input, actor))); }
    @PostMapping("/access-requests/{id}/submit") public ResponseEntity<ApiResponse<AccessRequestResponse>> submit(@PathVariable long id, @RequestParam long expectedVersion, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Access request submission evaluated", service.submit(id, expectedVersion, actor))); }
    @PostMapping("/access-requests/{id}/withdraw") public ResponseEntity<ApiResponse<AccessRequestResponse>> withdraw(@PathVariable long id, @RequestParam long expectedVersion, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Access request withdrawn", service.withdraw(id, expectedVersion, actor))); }
    @GetMapping("/access-requests") public ResponseEntity<ApiResponse<PageResponse<AccessRequestResponse>>> mine(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Access requests retrieved", service.mine(page, size, actor))); }
    @GetMapping("/access-requests/{id}") public ResponseEntity<ApiResponse<AccessRequestResponse>> detail(@PathVariable long id, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Access request retrieved", service.detail(id, actor))); }
    @GetMapping("/approval-tasks") public ResponseEntity<ApiResponse<PageResponse<ApprovalTaskResponse>>> inbox(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Approval inbox retrieved", service.inbox(page, size, actor))); }
    @PostMapping("/approval-tasks/{id}/decision") public ResponseEntity<ApiResponse<ApprovalTaskResponse>> decide(@PathVariable long id, @Valid @RequestBody DecisionRequest input, @AuthenticationPrincipal UserPrincipal actor) { return ResponseEntity.ok(ApiResponse.success("Approval decision recorded", service.decide(id, input, actor))); }
}
