package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.seat.CompanySeatService;
import com.hyrrapp.modules.billing.seat.SeatAllocationStatus;
import com.hyrrapp.modules.billing.seat.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/billing/company/{companyId}/seats")
@RequiredArgsConstructor
@Slf4j
public class CompanySeatCustomerController {

    private final CompanySeatService companySeatService;

    @GetMapping("/inventory")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanySeatInventoryDto>> getSeatInventory(
            @PathVariable("companyId") Long companyId,
            Authentication auth
    ) {
        CompanySeatInventoryDto inventory = companySeatService.getSeatInventory(companyId, auth);
        return ResponseEntity.ok(ApiResponse.success("Seat inventory retrieved successfully", inventory));
    }

    @GetMapping("/allocations")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CompanySeatAllocationDto>>> getAllocations(
            @PathVariable("companyId") Long companyId,
            @RequestParam(value = "status", required = false) SeatAllocationStatus status,
            Authentication auth
    ) {
        List<CompanySeatAllocationDto> allocations = companySeatService.getAllocations(companyId, status, auth);
        return ResponseEntity.ok(ApiResponse.success("Seat allocations retrieved successfully", allocations));
    }

    @PostMapping("/allocate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanySeatAllocationDto>> allocateSeat(
            @PathVariable("companyId") Long companyId,
            @Valid @RequestBody AllocateSeatRequest request,
            Authentication auth
    ) {
        CompanySeatAllocationDto allocation = companySeatService.allocateSeat(companyId, request, auth);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Seat allocated successfully", allocation));
    }

    @PostMapping("/allocations/{allocationId}/release")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanySeatAllocationDto>> releaseSeat(
            @PathVariable("companyId") Long companyId,
            @PathVariable("allocationId") Long allocationId,
            @RequestBody(required = false) ReleaseSeatRequest request,
            Authentication auth
    ) {
        CompanySeatAllocationDto allocation = companySeatService.releaseSeat(companyId, allocationId, request, auth);
        return ResponseEntity.ok(ApiResponse.success("Seat released successfully", allocation));
    }

    @PostMapping("/allocations/{allocationId}/reassign")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanySeatAllocationDto>> reassignSeat(
            @PathVariable("companyId") Long companyId,
            @PathVariable("allocationId") Long allocationId,
            @Valid @RequestBody ReassignSeatRequest request,
            Authentication auth
    ) {
        CompanySeatAllocationDto allocation = companySeatService.reassignSeat(companyId, allocationId, request, auth);
        return ResponseEntity.ok(ApiResponse.success("Seat reassigned successfully", allocation));
    }

    @GetMapping("/eligible-members")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<EligibleMemberDto>>> getEligibleMembers(
            @PathVariable("companyId") Long companyId,
            Authentication auth
    ) {
        List<EligibleMemberDto> members = companySeatService.getEligibleMembers(companyId, auth);
        return ResponseEntity.ok(ApiResponse.success("Eligible company members retrieved successfully", members));
    }

    @GetMapping("/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CompanySeatAllocationHistoryDto>>> getAllocationHistory(
            @PathVariable("companyId") Long companyId,
            Authentication auth
    ) {
        List<CompanySeatAllocationHistoryDto> history = companySeatService.getAllocationHistory(companyId, auth);
        return ResponseEntity.ok(ApiResponse.success("Seat allocation history retrieved successfully", history));
    }

    @PutMapping("/policy")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanySeatInventoryDto>> updateSeatPolicy(
            @PathVariable("companyId") Long companyId,
            @RequestBody UpdateSeatPolicyRequest request,
            Authentication auth
    ) {
        CompanySeatInventoryDto inventory = companySeatService.updateSeatPolicy(companyId, request, auth);
        return ResponseEntity.ok(ApiResponse.success("Seat policy updated successfully", inventory));
    }

    @PostMapping("/reconcile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanySeatInventoryDto>> reconcileSeats(
            @PathVariable("companyId") Long companyId,
            Authentication auth
    ) {
        CompanySeatInventoryDto inventory = companySeatService.reconcileSeatAllocations(companyId, auth);
        return ResponseEntity.ok(ApiResponse.success("Seat allocations reconciled successfully", inventory));
    }
}
