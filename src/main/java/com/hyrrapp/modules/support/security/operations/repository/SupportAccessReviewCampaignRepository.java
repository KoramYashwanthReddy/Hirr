package com.hyrrapp.modules.support.security.operations.repository;

import com.hyrrapp.modules.support.security.operations.entity.SupportAccessReviewCampaignEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAccessReviewCampaignRepository extends JpaRepository<SupportAccessReviewCampaignEntity, Long> {

    Optional<SupportAccessReviewCampaignEntity> findByCampaignId(String campaignId);

    List<SupportAccessReviewCampaignEntity> findByStatus(String status);

    List<SupportAccessReviewCampaignEntity> findByCompanyId(Long companyId);

    List<SupportAccessReviewCampaignEntity> findTop20ByOrderByCreatedAtDesc();
}

