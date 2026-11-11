package com.hyrrapp.modules.referral.superadmin.killswitch.repository;

import com.hyrrapp.modules.referral.superadmin.killswitch.entity.ReferralEmergencyControlEntity;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlScope;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralEmergencyControlRepository extends JpaRepository<ReferralEmergencyControlEntity, Long> {

    Optional<ReferralEmergencyControlEntity> findByControlTypeAndScopeAndTargetCampaignId(
            ReferralEmergencyControlType controlType,
            EmergencyControlScope scope,
            Long targetCampaignId
    );

    List<ReferralEmergencyControlEntity> findByActiveTrue();

    List<ReferralEmergencyControlEntity> findByScope(EmergencyControlScope scope);

    List<ReferralEmergencyControlEntity> findByTargetCampaignId(Long targetCampaignId);

    boolean existsByControlTypeAndActiveTrue(ReferralEmergencyControlType controlType);

    boolean existsByControlTypeAndScopeAndActiveTrue(
            ReferralEmergencyControlType controlType,
            EmergencyControlScope scope
    );

    @Query("SELECT COUNT(c) > 0 FROM ReferralEmergencyControlEntity c WHERE " +
           "c.active = true AND " +
           "(c.controlType = 'GLOBAL_REFERRAL_SUSPENSION' OR " +
           "(c.controlType = :controlType AND (c.scope = 'GLOBAL' OR (:campaignId IS NOT NULL AND c.targetCampaignId = :campaignId))))")
    boolean isOperationBlocked(
            @Param("controlType") ReferralEmergencyControlType controlType,
            @Param("campaignId") Long campaignId
    );
}

