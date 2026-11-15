package com.hyrrapp.common.recovery.repository;

import com.hyrrapp.common.recovery.entity.SupportRecoveryPlanEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportRecoveryPlanRepository extends JpaRepository<SupportRecoveryPlanEntity, Long> {
    Optional<SupportRecoveryPlanEntity> findByPlanId(String planId);
    List<SupportRecoveryPlanEntity> findTop50ByOrderByCreatedAtDesc();
    List<SupportRecoveryPlanEntity> findByStatusOrderByCreatedAtDesc(String status);
    boolean existsByPlanId(String planId);
}

