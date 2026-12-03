package com.hyrrapp.common.iam.certification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CertificationHistoryRepository extends JpaRepository<CertificationHistoryEntity, Long> {
    List<CertificationHistoryEntity> findByCampaignIdOrderByCreatedAtDescIdDesc(Long campaignId);
}
