package com.hyrrapp.common.policy.enforcement.repository;

import com.hyrrapp.common.policy.enforcement.entity.EnforcementModeHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EnforcementModeHistoryRepository extends JpaRepository<EnforcementModeHistoryEntity, Long> {
    List<EnforcementModeHistoryEntity> findByConfigIdOrderByCreatedAtDescIdDesc(String configId);
    List<EnforcementModeHistoryEntity> findTop50ByOrderByCreatedAtDescIdDesc();
}
