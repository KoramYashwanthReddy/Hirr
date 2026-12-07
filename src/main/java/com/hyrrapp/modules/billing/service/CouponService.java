package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.CouponStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Map;

public interface CouponService {

    // Customer operations
    CouponValidationResponse validateCoupon(CouponValidationRequest request, Authentication auth);

    CouponRedemptionDto reserveCoupon(ReserveCouponRequest request, Authentication auth);

    void releaseCouponReservation(String redemptionKey, String reason, Authentication auth);

    void finalizeCouponRedemption(String redemptionKey, Long transactionId, Long invoiceId, Long subscriptionId);

    List<CouponRedemptionDto> getCustomerRedemptions(Authentication auth);

    List<AvailableCouponDto> getAvailableCoupons(
            Long planId,
            java.math.BigDecimal purchaseAmount,
            com.hyrrapp.modules.billing.entity.BillingInterval billingInterval,
            String currency,
            Authentication auth);

    // Super Admin operations
    CouponDto createCoupon(CreateCouponRequest request, String actorEmail);

    CouponDto updateCoupon(Long couponId, UpdateCouponRequest request, String actorEmail);

    CouponDto publishCoupon(Long couponId, String actorEmail);

    CouponDto disableCoupon(Long couponId, String actorEmail);

    void deleteCoupon(Long couponId, String actorEmail);

    CouponDto getCouponById(Long couponId);

    Page<CouponDto> listCoupons(CouponStatus status, String search, Pageable pageable);

    List<CouponRedemptionDto> listCouponRedemptions(Long couponId);

    Map<String, Object> getCouponStats();
}
