package com.hyrrapp.modules.support.security.operations.repository;

import com.hyrrapp.modules.support.security.operations.entity.SupportAccessReviewItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAccessReviewItemRepository extends JpaRepository<SupportAccessReviewItemEntity, Long>,
        JpaSpecificationExecutor<SupportAccessReviewItemEntity> {

    Optional<SupportAccessReviewItemEntity> findByItemId(String itemId);

    List<SupportAccessReviewItemEntity> findByCampaignId(String campaignId);

    List<SupportAccessReviewItemEntity> findByCampaignIdAndDecision(String campaignId, String decision);

    List<SupportAccessReviewItemEntity> findByAssignedReviewer(String assignedReviewer);
}

