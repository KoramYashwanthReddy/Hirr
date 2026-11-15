package com.hyrrapp.common.acceptance.repository;

import com.hyrrapp.common.acceptance.entity.SupportAcceptanceDefectEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAcceptanceDefectRepository extends JpaRepository<SupportAcceptanceDefectEntity, Long> {
    Optional<SupportAcceptanceDefectEntity> findByDefectId(String defectId);
    List<SupportAcceptanceDefectEntity> findByCampaignIdOrderByCreatedAtDesc(String campaignId);
    List<SupportAcceptanceDefectEntity> findAllByOrderByCreatedAtDesc();
    long countByStatus(String status);
    long countBySeverity(String severity);
}

