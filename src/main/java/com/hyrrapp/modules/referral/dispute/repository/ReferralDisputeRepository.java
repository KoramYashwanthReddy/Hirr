package com.hyrrapp.modules.referral.dispute.repository;

import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeEntity;
import com.hyrrapp.modules.referral.dispute.enums.DisputeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralDisputeRepository extends JpaRepository<ReferralDisputeEntity, Long>, JpaSpecificationExecutor<ReferralDisputeEntity> {

    Optional<ReferralDisputeEntity> findByDisputeReference(String disputeReference);

    Page<ReferralDisputeEntity> findBySubmitterUserId(Long submitterUserId, Pageable pageable);

    Page<ReferralDisputeEntity> findByCompanyId(Long companyId, Pageable pageable);

    List<ReferralDisputeEntity> findByReferralSubmissionId(Long referralSubmissionId);

    @Query("SELECT d FROM ReferralDisputeEntity d WHERE d.referralSubmissionId = :submissionId AND d.status NOT IN ('RESOLVED', 'REJECTED', 'WITHDRAWN', 'CLOSED')")
    List<ReferralDisputeEntity> findActiveDisputesBySubmissionId(@Param("submissionId") Long submissionId);

    long countByStatus(DisputeStatus status);

    long countByCompanyIdAndStatus(Long companyId, DisputeStatus status);

    @Query("SELECT COUNT(d) FROM ReferralDisputeEntity d WHERE d.adjustmentRequired = true AND (d.adjustmentStatus IS NULL OR d.adjustmentStatus IN ('REQUESTED', 'UNDER_REVIEW', 'AUTHORIZED'))")
    long countPendingAdjustments();
}

