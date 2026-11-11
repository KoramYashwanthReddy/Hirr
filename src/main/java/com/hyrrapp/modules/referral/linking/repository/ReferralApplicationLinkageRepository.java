package com.hyrrapp.modules.referral.linking.repository;

import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralApplicationLinkageRepository extends JpaRepository<ReferralApplicationLinkageEntity, Long> {

    Optional<ReferralApplicationLinkageEntity> findByLinkageReference(String linkageReference);

    Optional<ReferralApplicationLinkageEntity> findFirstByJobApplicationIdAndIsAuthoritativeTrue(Long jobApplicationId);

    Optional<ReferralApplicationLinkageEntity> findFirstByReferralSubmissionIdAndIsAuthoritativeTrue(Long referralSubmissionId);

    List<ReferralApplicationLinkageEntity> findByJobApplicationIdOrderByCreatedAtDesc(Long jobApplicationId);

    Optional<ReferralApplicationLinkageEntity> findByReferralSubmissionIdAndJobApplicationId(Long referralSubmissionId, Long jobApplicationId);

    List<ReferralApplicationLinkageEntity> findByReferralSubmissionIdOrderByCreatedAtDesc(Long referralSubmissionId);

    List<ReferralApplicationLinkageEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<ReferralApplicationLinkageEntity> findByCandidateUserIdOrderByCreatedAtDesc(Long candidateUserId);

    boolean existsByJobApplicationIdAndIsAuthoritativeTrue(Long jobApplicationId);
}

