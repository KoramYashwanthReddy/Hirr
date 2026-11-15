package com.hyrrapp.common.acceptance.repository;

import com.hyrrapp.common.acceptance.entity.SupportAcceptanceAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportAcceptanceAuditRepository extends JpaRepository<SupportAcceptanceAuditEntity, Long> {
    List<SupportAcceptanceAuditEntity> findByCampaignIdOrderByTimestampDesc(String campaignId);
    List<SupportAcceptanceAuditEntity> findAllByOrderByTimestampDesc();
    List<SupportAcceptanceAuditEntity> findTop20ByOrderByTimestampDesc();
}

