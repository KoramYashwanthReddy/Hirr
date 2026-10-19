package com.hyrrapp.modules.billing.domain.service;

import com.hyrrapp.modules.billing.domain.exception.CouponValidationException;
import com.hyrrapp.modules.billing.domain.model.DiscountCalculationResult;
import com.hyrrapp.modules.billing.entity.CouponEntity;
import com.hyrrapp.modules.billing.entity.DiscountType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Dedicated, deterministic financial calculation component for coupon discounts and promotions.
 *
 * Rules:
 * - All monetary arithmetic uses precise BigDecimal with RoundingMode.HALF_UP.
 * - Zero floating-point arithmetic.
 * - Currency compatibility strictly enforced for fixed-amount discounts.
 * - Discount amount never exceeds eligible purchase amount.
 * - Final payable amount is never negative.
 */
@Component
public class DiscountCalculator {

    public DiscountCalculationResult calculateDiscount(CouponEntity coupon, BigDecimal eligibleAmount, String currency) {
        if (coupon == null) {
            throw new CouponValidationException("Coupon cannot be null");
        }
        if (eligibleAmount == null || eligibleAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new CouponValidationException("Eligible purchase amount must be non-negative");
        }

        String targetCurrency = currency != null && !currency.isBlank() ? currency : "INR";

        // 1. Minimum purchase amount validation
        if (coupon.getMinPurchaseAmount() != null && coupon.getMinPurchaseAmount().compareTo(BigDecimal.ZERO) > 0) {
            if (eligibleAmount.compareTo(coupon.getMinPurchaseAmount()) < 0) {
                return DiscountCalculationResult.builder()
                        .couponCode(coupon.getCode())
                        .discountType(coupon.getDiscountType())
                        .discountValue(coupon.getDiscountValue())
                        .eligibleAmount(eligibleAmount.setScale(2, RoundingMode.HALF_UP))
                        .discountAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .finalAmount(eligibleAmount.setScale(2, RoundingMode.HALF_UP))
                        .currency(targetCurrency)
                        .duration(coupon.getDuration())
                        .durationInMonths(coupon.getDurationInMonths())
                        .valid(false)
                        .rejectionReason(String.format("Purchase amount %s %s is below minimum required %s %s",
                                eligibleAmount, targetCurrency, coupon.getMinPurchaseAmount(), targetCurrency))
                        .build();
            }
        }

        // 2. Fixed amount currency check
        if (coupon.getDiscountType() == DiscountType.FIXED_AMOUNT) {
            if (!coupon.getCurrency().equalsIgnoreCase(targetCurrency)) {
                return DiscountCalculationResult.builder()
                        .couponCode(coupon.getCode())
                        .discountType(coupon.getDiscountType())
                        .discountValue(coupon.getDiscountValue())
                        .eligibleAmount(eligibleAmount.setScale(2, RoundingMode.HALF_UP))
                        .discountAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .finalAmount(eligibleAmount.setScale(2, RoundingMode.HALF_UP))
                        .currency(targetCurrency)
                        .duration(coupon.getDuration())
                        .durationInMonths(coupon.getDurationInMonths())
                        .valid(false)
                        .rejectionReason(String.format("Coupon currency %s does not match purchase currency %s",
                                coupon.getCurrency(), targetCurrency))
                        .build();
            }
        }

        // 3. Discount calculation
        BigDecimal discountAmount;
        if (coupon.getDiscountType() == DiscountType.PERCENTAGE) {
            BigDecimal rawDiscount = eligibleAmount
                    .multiply(coupon.getDiscountValue())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

            if (coupon.getMaxDiscountAmount() != null && coupon.getMaxDiscountAmount().compareTo(BigDecimal.ZERO) > 0
                    && rawDiscount.compareTo(coupon.getMaxDiscountAmount()) > 0) {
                discountAmount = coupon.getMaxDiscountAmount().setScale(2, RoundingMode.HALF_UP);
            } else {
                discountAmount = rawDiscount.setScale(2, RoundingMode.HALF_UP);
            }
        } else {
            // FIXED_AMOUNT
            discountAmount = coupon.getDiscountValue().min(eligibleAmount).setScale(2, RoundingMode.HALF_UP);
        }

        // Cap discount so it cannot exceed eligible amount
        if (discountAmount.compareTo(eligibleAmount) > 0) {
            discountAmount = eligibleAmount.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal finalAmount = eligibleAmount.subtract(discountAmount).setScale(2, RoundingMode.HALF_UP);
        if (finalAmount.compareTo(BigDecimal.ZERO) < 0) {
            finalAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        return DiscountCalculationResult.builder()
                .couponCode(coupon.getCode())
                .discountType(coupon.getDiscountType())
                .discountValue(coupon.getDiscountValue())
                .eligibleAmount(eligibleAmount.setScale(2, RoundingMode.HALF_UP))
                .discountAmount(discountAmount)
                .finalAmount(finalAmount)
                .currency(targetCurrency)
                .duration(coupon.getDuration())
                .durationInMonths(coupon.getDurationInMonths())
                .valid(true)
                .build();
    }

    public DiscountCalculationResult calculate(BigDecimal eligibleAmount, String currency, CouponEntity coupon) {
        DiscountCalculationResult result = calculateDiscount(coupon, eligibleAmount, currency);
        if (!result.isValid()) {
            throw new CouponValidationException(result.getRejectionReason());
        }
        return result;
    }
}
