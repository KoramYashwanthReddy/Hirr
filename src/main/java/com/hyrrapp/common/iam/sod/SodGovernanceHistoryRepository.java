package com.hyrrapp.common.iam.sod;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SodGovernanceHistoryRepository extends JpaRepository<SodGovernanceHistoryEntity, Long> {
    List<SodGovernanceHistoryEntity> findByRequestIdOrderByCreatedAtDescIdDesc(Long requestId);
    List<SodGovernanceHistoryEntity> findTop50ByOrderByCreatedAtDescIdDesc();
}
