package com.hyrrapp.common.acceptance.repository;

import com.hyrrapp.common.acceptance.entity.SupportAcceptanceExecutionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAcceptanceExecutionRepository extends JpaRepository<SupportAcceptanceExecutionEntity, Long> {
    Optional<SupportAcceptanceExecutionEntity> findByExecutionId(String executionId);
    List<SupportAcceptanceExecutionEntity> findByCampaignIdOrderByExecutedAtAsc(String campaignId);
    List<SupportAcceptanceExecutionEntity> findByDimensionOrderByExecutedAtAsc(String dimension);
    long countByVerdict(String verdict);
}

