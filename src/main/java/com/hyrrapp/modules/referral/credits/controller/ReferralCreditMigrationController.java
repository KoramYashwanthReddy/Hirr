package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.ExecuteCreditMigrationRequest;
import com.hyrrapp.modules.referral.credits.dto.ReferralCreditMigrationExceptionDto;
import com.hyrrapp.modules.referral.credits.dto.ReferralCreditMigrationRunDto;
import com.hyrrapp.modules.referral.credits.dto.ResolveCreditMigrationExceptionRequest;
import com.hyrrapp.modules.referral.credits.enums.MigrationExceptionResolutionStatus;
import com.hyrrapp.modules.referral.credits.service.ReferralCreditMigrationVerificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/referral-credits-migration")
@RequiredArgsConstructor
public class ReferralCreditMigrationController {

    private final ReferralCreditMigrationVerificationService migrationVerificationService;

    @PostMapping("/runs")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<ReferralCreditMigrationRunDto>> executeMigrationAndVerification(
            @Valid @RequestBody ExecuteCreditMigrationRequest request,
            Authentication authentication) {
        ReferralCreditMigrationRunDto result = migrationVerificationService.executeMigrationAndVerification(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral credit migration and verification run completed", result));
    }

    @GetMapping("/runs/{runReference}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<ReferralCreditMigrationRunDto>> getMigrationRun(
            @PathVariable String runReference,
            Authentication authentication) {
        ReferralCreditMigrationRunDto result = migrationVerificationService.getMigrationRun(runReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Migration run retrieved", result));
    }

    @GetMapping("/runs")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<List<ReferralCreditMigrationRunDto>>> listMigrationRuns(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        List<ReferralCreditMigrationRunDto> runs = migrationVerificationService.listMigrationRuns(companyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Migration runs retrieved", runs));
    }

    @GetMapping("/exceptions")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<List<ReferralCreditMigrationExceptionDto>>> listMigrationExceptions(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) MigrationExceptionResolutionStatus status,
            Authentication authentication) {
        List<ReferralCreditMigrationExceptionDto> exceptions = migrationVerificationService
                .listMigrationExceptions(companyId, status, authentication);
        return ResponseEntity.ok(ApiResponse.success("Migration exceptions retrieved", exceptions));
    }

    @PostMapping("/exceptions/{exceptionReference}/resolve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<ReferralCreditMigrationExceptionDto>> resolveMigrationException(
            @PathVariable String exceptionReference,
            @Valid @RequestBody ResolveCreditMigrationExceptionRequest request,
            Authentication authentication) {
        ReferralCreditMigrationExceptionDto resolved = migrationVerificationService
                .resolveMigrationException(exceptionReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Migration exception resolved", resolved));
    }
}
