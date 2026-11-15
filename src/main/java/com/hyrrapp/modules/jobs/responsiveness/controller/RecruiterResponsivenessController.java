package com.hyrrapp.modules.jobs.responsiveness.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.responsiveness.dto.CreateCommitmentRequest;
import com.hyrrapp.modules.jobs.responsiveness.dto.RecruiterResponseCommitmentDto;
import com.hyrrapp.modules.jobs.responsiveness.dto.UpdateCommitmentRequest;
import com.hyrrapp.modules.jobs.responsiveness.service.RecruiterResponseCommitmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/recruiter/responsiveness", "/api/v1/recruiter/responsiveness"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class RecruiterResponsivenessController {

    private final RecruiterResponseCommitmentService commitmentService;

    @PostMapping("/commitments")
    public ResponseEntity<ApiResponse<RecruiterResponseCommitmentDto>> createCommitment(
            @Valid @RequestBody CreateCommitmentRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actorEmail = userPrincipal != null ? userPrincipal.getUsername() : null;
        RecruiterResponseCommitmentDto created = commitmentService.createCommitment(request, actorEmail);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Response commitment created successfully", created));
    }

    @PutMapping("/commitments/{id}")
    public ResponseEntity<ApiResponse<RecruiterResponseCommitmentDto>> updateCommitment(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCommitmentRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actorEmail = userPrincipal != null ? userPrincipal.getUsername() : null;
        RecruiterResponseCommitmentDto updated = commitmentService.updateCommitment(id, request, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Response commitment updated successfully", updated));
    }

    @PostMapping("/commitments/{id}/activate")
    public ResponseEntity<ApiResponse<RecruiterResponseCommitmentDto>> activateCommitment(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actorEmail = userPrincipal != null ? userPrincipal.getUsername() : null;
        RecruiterResponseCommitmentDto activated = commitmentService.activateCommitment(id, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Response commitment activated successfully", activated));
    }

    @PostMapping("/commitments/{id}/withdraw")
    public ResponseEntity<ApiResponse<RecruiterResponseCommitmentDto>> withdrawCommitment(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actorEmail = userPrincipal != null ? userPrincipal.getUsername() : null;
        RecruiterResponseCommitmentDto withdrawn = commitmentService.withdrawCommitment(id, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Response commitment withdrawn successfully", withdrawn));
    }

    @GetMapping("/commitments/company/{companyId}")
    public ResponseEntity<ApiResponse<List<RecruiterResponseCommitmentDto>>> getCompanyCommitments(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String actorEmail = userPrincipal != null ? userPrincipal.getUsername() : null;
        List<RecruiterResponseCommitmentDto> commitments = commitmentService.getCommitmentsForCompany(companyId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Company response commitments retrieved successfully", commitments));
    }

    @GetMapping("/commitments/job/{jobId}")
    public ResponseEntity<ApiResponse<RecruiterResponseCommitmentDto>> getEffectiveJobCommitment(
            @PathVariable Long jobId) {

        RecruiterResponseCommitmentDto effective = commitmentService.getEffectiveCommitmentForJob(jobId)
                .orElse(null);
        return ResponseEntity.ok(ApiResponse.success("Effective response commitment retrieved successfully", effective));
    }
}

