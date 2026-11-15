package com.hyrrapp.modules.support.ai.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationRequest;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationResponse;
import com.hyrrapp.modules.support.ai.service.AiSupportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/ai")
@RequiredArgsConstructor
public class AiExecutionController {

    private final AiSupportService aiSupportService;

    @PostMapping("/execute")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteAiOperations(principal)")
    public ResponseEntity<ExecuteAiOperationResponse> executeOperation(
            @Valid @RequestBody ExecuteAiOperationRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorRole = principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority() : "UNKNOWN";

        ExecuteAiOperationResponse response = aiSupportService.executeOperation(request, actorId, actorRole);
        return ResponseEntity.ok(response);
    }
}

