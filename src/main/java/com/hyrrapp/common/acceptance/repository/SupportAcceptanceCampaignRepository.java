package com.hyrrapp.common.acceptance.repository;

import com.hyrrapp.common.acceptance.entity.SupportAcceptanceCampaignEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAcceptanceCampaignRepository extends JpaRepository<SupportAcceptanceCampaignEntity, Long> {
    Optional<SupportAcceptanceCampaignEntity> findByCampaignId(String campaignId);
    List<SupportAcceptanceCampaignEntity> findAllByOrderByStartedAtDesc();
    long countByVerdict(String verdict);
}

