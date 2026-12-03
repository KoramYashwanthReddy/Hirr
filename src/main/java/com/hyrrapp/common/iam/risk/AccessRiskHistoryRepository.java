package com.hyrrapp.common.iam.risk;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccessRiskHistoryRepository extends JpaRepository<AccessRiskHistoryEntity, Long> {
    List<AccessRiskHistoryEntity> findByFindingIdOrderByCreatedAtDescIdDesc(Long findingId);
}
