package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.CouponRedemptionEntity;
import com.hyrrapp.modules.billing.entity.RedemptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface CouponRedemptionRepository extends JpaRepository<CouponRedemptionEntity, Long> {

    Optional<CouponRedemptionEntity> findByRedemptionKey(String redemptionKey);

    Optional<CouponRedemptionEntity> findByIdempotencyKey(String idempotencyKey);

    List<CouponRedemptionEntity> findByCouponIdOrderByCreatedAtDesc(Long couponId);

    List<CouponRedemptionEntity> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<CouponRedemptionEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<CouponRedemptionEntity> findByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId);

    default List<CouponRedemptionEntity> findAllByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId) {
        return findByBillingAccountIdOrderByCreatedAtDesc(billingAccountId);
    }

    long countByCouponIdAndStatusIn(Long couponId, List<RedemptionStatus> statuses);

    long countByCouponIdAndUserIdAndStatusIn(Long couponId, Long userId, List<RedemptionStatus> statuses);

    long countByCouponIdAndCompanyIdAndStatusIn(Long couponId, Long companyId, List<RedemptionStatus> statuses);

    long countByCouponIdAndBillingAccountIdAndStatusIn(Long couponId, Long billingAccountId, List<RedemptionStatus> statuses);

    @Query("SELECT COALESCE(SUM(r.discountAmount), 0) FROM CouponRedemptionEntity r WHERE r.status = 'APPLIED'")
    BigDecimal calculateTotalDiscountAwarded();

    long countByStatus(RedemptionStatus status);
}
