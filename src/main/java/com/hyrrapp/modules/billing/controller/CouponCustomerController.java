package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.service.CouponService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Customer and tenant self-service controller for coupon validation, pricing previews,
 * reservations, and redemption history.
 *
 * All operations enforce server-side tenant isolation through BillingOwnershipGuard.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/billing/coupons")
@RequiredArgsConstructor
public class CouponCustomerController {

    private final CouponService couponService;

    @PostMapping("/validate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> validateCoupon(
            @Valid @RequestBody CouponValidationRequest request,
            Authentication authentication) {
        CouponValidationResponse response = couponService.validateCoupon(request, authentication);
        return ResponseEntity.ok(Map.of(
                "success", response.isEligible(),
                "data", response
        ));
    }

    @PostMapping("/preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> previewCouponDiscount(
            @Valid @RequestBody CouponValidationRequest request,
            Authentication authentication) {
        CouponValidationResponse response = couponService.validateCoupon(request, authentication);
        return ResponseEntity.ok(Map.of(
                "success", response.isEligible(),
                "preview", response
        ));
    }

    @PostMapping("/reserve")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> reserveCoupon(
            @Valid @RequestBody ReserveCouponRequest request,
            Authentication authentication) {
        CouponRedemptionDto redemption = couponService.reserveCoupon(request, authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Coupon successfully reserved for checkout",
                "redemption", redemption
        ));
    }

    @PostMapping("/release")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> releaseCouponReservation(
            @RequestParam String redemptionKey,
            @RequestParam(required = false, defaultValue = "Customer canceled checkout") String reason,
            Authentication authentication) {
        couponService.releaseCouponReservation(redemptionKey, reason, authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Coupon reservation successfully released"
        ));
    }

    @GetMapping("/available")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> getAvailableCoupons(
            @RequestParam(required = false) Long planId,
            @RequestParam(required = false) java.math.BigDecimal purchaseAmount,
            @RequestParam(required = false) com.hyrrapp.modules.billing.entity.BillingInterval billingInterval,
            @RequestParam(required = false) String currency,
            Authentication authentication) {
        List<AvailableCouponDto> coupons = couponService.getAvailableCoupons(
                planId, purchaseAmount, billingInterval, currency, authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "count", coupons.size(),
                "coupons", coupons
        ));
    }

    @GetMapping("/redemptions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> getCustomerRedemptions(Authentication authentication) {
        List<CouponRedemptionDto> redemptions = couponService.getCustomerRedemptions(authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "count", redemptions.size(),
                "redemptions", redemptions
        ));
    }
}
