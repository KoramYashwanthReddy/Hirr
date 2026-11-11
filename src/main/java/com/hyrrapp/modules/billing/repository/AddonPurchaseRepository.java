package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.AddonPurchaseEntity;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AddonPurchaseRepository extends JpaRepository<AddonPurchaseEntity, Long> {
    List<AddonPurchaseEntity> findByAccountIdAndAudience(Long accountId, PlanAudience audience);
    List<AddonPurchaseEntity> findByAccountIdAndAudienceAndRemainingCreditsGreaterThan(Long accountId, PlanAudience audience, Integer minCredits);
    List<AddonPurchaseEntity> findByAccountIdAndAudienceAndAddonId(Long accountId, PlanAudience audience, Long addonId);
    Optional<AddonPurchaseEntity> findByRedemptionReference(String redemptionReference);
}
