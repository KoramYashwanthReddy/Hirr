package com.hyrrapp.modules.support.technical.reproduction.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.reproduction.dto.*;
import com.hyrrapp.modules.support.technical.reproduction.service.EngineeringHandoffService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/technical/engineering-handoffs")
@RequiredArgsConstructor
public class EngineeringHandoffController {

    private final EngineeringHandoffService handoffService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canManageEngineeringHandoffs()")
    public ResponseEntity<EngineeringHandoffDto> createEngineeringHandoff(
            @Valid @RequestBody CreateEngineeringHandoffRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EngineeringHandoffDto created = handoffService.createEngineeringHandoff(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{handoffId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewEngineeringHandoffs()")
    public ResponseEntity<EngineeringHandoffDto> getEngineeringHandoffById(@PathVariable String handoffId) {
        return ResponseEntity.ok(handoffService.getEngineeringHandoffById(handoffId));
    }

    @GetMapping("/case/{caseId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewEngineeringHandoffs()")
    public ResponseEntity<List<EngineeringHandoffDto>> getEngineeringHandoffsForCase(@PathVariable String caseId) {
        return ResponseEntity.ok(handoffService.getEngineeringHandoffsForCase(caseId));
    }

    @GetMapping("/report/{reportId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewEngineeringHandoffs()")
    public ResponseEntity<List<EngineeringHandoffDto>> getEngineeringHandoffsForReport(@PathVariable String reportId) {
        return ResponseEntity.ok(handoffService.getEngineeringHandoffsForReport(reportId));
    }

    @PutMapping("/{handoffId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageEngineeringHandoffs()")
    public ResponseEntity<EngineeringHandoffDto> updateEngineeringHandoff(
            @PathVariable String handoffId,
            @RequestBody UpdateEngineeringHandoffRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(handoffService.updateEngineeringHandoff(handoffId, request, principal));
    }

    @GetMapping("/{handoffId}/readiness")
    @PreAuthorize("@supportSecurityEvaluator.canViewEngineeringHandoffs()")
    public ResponseEntity<HandoffReadinessDto> evaluateReadiness(@PathVariable String handoffId) {
        return ResponseEntity.ok(handoffService.evaluateReadiness(handoffId));
    }

    @PostMapping("/{handoffId}/submit")
    @PreAuthorize("@supportSecurityEvaluator.canManageEngineeringHandoffs()")
    public ResponseEntity<EngineeringHandoffDto> submitHandoff(
            @PathVariable String handoffId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(handoffService.submitHandoff(handoffId, principal));
    }

    @PostMapping("/{handoffId}/accept")
    @PreAuthorize("@supportSecurityEvaluator.canAcceptOrRespondEngineeringHandoff()")
    public ResponseEntity<EngineeringHandoffDto> acceptHandoff(
            @PathVariable String handoffId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        String targetAssigneeId = body != null ? body.get("targetAssigneeId") : null;
        String targetAssigneeName = body != null ? body.get("targetAssigneeName") : null;
        return ResponseEntity.ok(handoffService.acceptHandoff(handoffId, targetAssigneeId, targetAssigneeName, principal));
    }

    @PostMapping("/{handoffId}/reject")
    @PreAuthorize("@supportSecurityEvaluator.canAcceptOrRespondEngineeringHandoff()")
    public ResponseEntity<EngineeringHandoffDto> rejectHandoff(
            @PathVariable String handoffId,
            @Valid @RequestBody RejectHandoffRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(handoffService.rejectHandoff(handoffId, request, principal));
    }

    @PostMapping("/{handoffId}/clarifications")
    @PreAuthorize("@supportSecurityEvaluator.canAcceptOrRespondEngineeringHandoff()")
    public ResponseEntity<HandoffClarificationDto> requestClarification(
            @PathVariable String handoffId,
            @Valid @RequestBody RequestClarificationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        HandoffClarificationDto clarif = handoffService.requestClarification(handoffId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(clarif);
    }

    @PostMapping("/clarifications/{clarificationId}/respond")
    @PreAuthorize("@supportSecurityEvaluator.canManageEngineeringHandoffs()")
    public ResponseEntity<HandoffClarificationDto> respondToClarification(
            @PathVariable String clarificationId,
            @Valid @RequestBody RespondClarificationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(handoffService.respondToClarification(clarificationId, request, principal));
    }

    @PostMapping("/{handoffId}/response")
    @PreAuthorize("@supportSecurityEvaluator.canAcceptOrRespondEngineeringHandoff()")
    public ResponseEntity<EngineeringHandoffDto> respondFromEngineering(
            @PathVariable String handoffId,
            @Valid @RequestBody EngineeringResponseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(handoffService.respondFromEngineering(handoffId, request, principal));
    }

    @PostMapping("/{handoffId}/complete")
    @PreAuthorize("@supportSecurityEvaluator.canAcceptOrRespondEngineeringHandoff()")
    public ResponseEntity<EngineeringHandoffDto> completeHandoff(
            @PathVariable String handoffId,
            @Valid @RequestBody CompleteHandoffRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(handoffService.completeHandoff(handoffId, request, principal));
    }
}
