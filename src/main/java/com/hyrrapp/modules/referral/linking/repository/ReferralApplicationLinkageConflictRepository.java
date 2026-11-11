package com.hyrrapp.modules.referral.linking.repository;

import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageConflictEntity;
import com.hyrrapp.modules.referral.linking.model.LinkageConflictStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralApplicationLinkageConflictRepository extends JpaRepository<ReferralApplicationLinkageConflictEntity, Long> {

    Optional<ReferralApplicationLinkageConflictEntity> findByConflictReference(String conflictReference);

    List<ReferralApplicationLinkageConflictEntity> findByJobApplicationId(Long jobApplicationId);

    List<ReferralApplicationLinkageConflictEntity> findByCompanyIdAndConflictStatus(Long companyId, LinkageConflictStatus status);

    List<ReferralApplicationLinkageConflictEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);
}

