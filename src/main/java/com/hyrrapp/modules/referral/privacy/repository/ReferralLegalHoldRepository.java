package com.hyrrapp.modules.referral.privacy.repository;

import com.hyrrapp.modules.referral.privacy.entity.ReferralLegalHoldEntity;
import com.hyrrapp.modules.referral.privacy.enums.ReferralLegalHoldScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralLegalHoldRepository extends JpaRepository<ReferralLegalHoldEntity, Long> {

    Optional<ReferralLegalHoldEntity> findByHoldRef(String holdRef);

    List<ReferralLegalHoldEntity> findByScopeAndTargetIdAndActiveTrue(ReferralLegalHoldScope scope, Long targetId);

    @Query("SELECT COUNT(h) > 0 FROM ReferralLegalHoldEntity h WHERE h.scope = :scope AND h.targetId = :targetId AND h.active = true")
    boolean existsActiveHold(@Param("scope") ReferralLegalHoldScope scope, @Param("targetId") Long targetId);

    List<ReferralLegalHoldEntity> findByActiveTrue();
}

