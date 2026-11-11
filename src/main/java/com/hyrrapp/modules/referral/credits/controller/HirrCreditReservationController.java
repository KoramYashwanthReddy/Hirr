package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for Hirr Credits reservation, consumption, release,
 * and transaction reversal engine (Module 64).
 */
@RestController
@RequestMapping("/api/v1/referral-credits")
@RequiredArgsConstructor
public class HirrCreditReservationController {

    private final HirrCreditReservationService reservationService;

    @PostMapping("/reservations")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditReservationDto>> createReservation(
            @Valid @RequestBody CreateCreditReservationRequest request,
            Authentication authentication
    ) {
        CreditReservationDto result = reservationService.createReservation(request, authentication);
        HttpStatus status = result.isIdempotentReplay() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status)
                .body(ApiResponse.success("Credit reservation processed", result));
    }

    @PostMapping("/reservations/consume")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditConsumptionResultDto>> consumeReservation(
            @Valid @RequestBody ConsumeCreditReservationRequest request,
            Authentication authentication
    ) {
        CreditConsumptionResultDto result = reservationService.consumeReservation(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit reservation consumed successfully", result));
    }

    @PostMapping("/reservations/direct-consume")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditConsumptionResultDto>> directConsume(
            @Valid @RequestBody DirectCreditConsumptionRequest request,
            Authentication authentication
    ) {
        CreditConsumptionResultDto result = reservationService.directConsume(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Direct credit consumption executed successfully", result));
    }

    @PostMapping("/reservations/release")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditReservationReleaseResultDto>> releaseReservation(
            @Valid @RequestBody ReleaseCreditReservationRequest request,
            Authentication authentication
    ) {
        CreditReservationReleaseResultDto result = reservationService.releaseReservation(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit reservation released successfully", result));
    }

    @PostMapping("/reservations/sweep-expired")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReservationExpirationSweepResultDto>> sweepExpiredReservations(
            @RequestParam(required = false, defaultValue = "50") Integer batchSize,
            Authentication authentication
    ) {
        ReservationExpirationSweepResultDto result = reservationService.sweepExpiredReservations(batchSize, authentication);
        return ResponseEntity.ok(ApiResponse.success("Expired reservations sweep executed", result));
    }

    @GetMapping("/reservations/{reservationReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditReservationDto>> getReservation(
            @PathVariable String reservationReference,
            Authentication authentication
    ) {
        CreditReservationDto result = reservationService.getReservationByReference(reservationReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit reservation retrieved", result));
    }

    @GetMapping("/reservations")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<CreditReservationDto>>> listReservations(
            @RequestParam(required = false) Long accountPositionId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long ownerUserId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        Page<CreditReservationDto> page = reservationService.listReservations(
                accountPositionId, companyId, ownerUserId, pageable, authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Credit reservations list retrieved", page));
    }

    @PostMapping("/reversals")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditTransactionReversalDto>> reverseTransaction(
            @Valid @RequestBody ReverseCreditTransactionRequest request,
            Authentication authentication
    ) {
        CreditTransactionReversalDto result = reservationService.reverseTransaction(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit transaction reversed via compensating entry", result));
    }
}

