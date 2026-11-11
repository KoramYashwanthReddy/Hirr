package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralIdentityFindingEntity;
import com.hyrrapp.modules.referral.model.IdentityFindingStatus;
import com.hyrrapp.modules.referral.model.IdentityRelationshipType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralIdentityFindingRepository extends JpaRepository<ReferralIdentityFindingEntity, Long> {

    List<ReferralIdentityFindingEntity> findByEvaluationId(Long evaluationId);

    List<ReferralIdentityFindingEntity> findByReferralIdAndFindingStatus(Long referralId, IdentityFindingStatus status);

    Page<ReferralIdentityFindingEntity> findByCompanyIdAndReferralIdOrderByDetectedAtDesc(Long companyId, Long referralId, Pageable pageable);

    Page<ReferralIdentityFindingEntity> findByCompanyIdAndRelationshipTypeOrderByDetectedAtDesc(
            Long companyId, IdentityRelationshipType relationshipType, Pageable pageable);

    Page<ReferralIdentityFindingEntity> findByCompanyIdOrderByDetectedAtDesc(Long companyId, Pageable pageable);

    Page<ReferralIdentityFindingEntity> findByRelationshipTypeOrderByDetectedAtDesc(
            IdentityRelationshipType relationshipType, Pageable pageable);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndRelationshipType(Long companyId, IdentityRelationshipType relationshipType);
}

