package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.seat.CompanySeatService;
import com.hyrrapp.modules.billing.seat.dto.AdjustSeatLimitRequest;
import com.hyrrapp.modules.billing.seat.dto.CompanySeatInventoryDto;
import com.hyrrapp.modules.billing.seat.dto.SuperAdminSeatDetailsDto;
import com.hyrrapp.modules.billing.seat.dto.SuperAdminSeatDirectoryItemDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/v1/billing/admin/seats", "/api/super-admin/billing/seats"})
@RequiredArgsConstructor
@Slf4j
public class SuperAdminSeatController {

    private final CompanySeatService companySeatService;

    @GetMapping("/directory")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<SuperAdminSeatDirectoryItemDto>>> getSeatDirectory(
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "overAllocated", required = false) Boolean overAllocated,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<SuperAdminSeatDirectoryItemDto> directory = companySeatService.getSuperAdminSeatDirectory(search, overAllocated, pageable);
        return ResponseEntity.ok(ApiResponse.success("Seat directory retrieved successfully", directory));
    }

    @GetMapping("/company/{companyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SuperAdminSeatDetailsDto>> getSeatDetails(
            @PathVariable("companyId") Long companyId
    ) {
        SuperAdminSeatDetailsDto details = companySeatService.getSuperAdminSeatDetails(companyId);
        return ResponseEntity.ok(ApiResponse.success("Seat details retrieved successfully", details));
    }

    @PostMapping("/company/{companyId}/adjust-limit")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CompanySeatInventoryDto>> adjustSeatLimit(
            @PathVariable("companyId") Long companyId,
            @Valid @RequestBody AdjustSeatLimitRequest request,
            Authentication auth
    ) {
        CompanySeatInventoryDto updated = companySeatService.adjustSeatLimit(companyId, request, auth);
        return ResponseEntity.ok(ApiResponse.success("Company seat limit adjusted successfully", updated));
    }
}
