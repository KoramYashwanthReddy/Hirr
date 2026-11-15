package com.hyrrapp.modules.support.manager.repository;

import com.hyrrapp.modules.support.manager.entity.SupportManagerAlertThresholdEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SupportManagerAlertThresholdRepository extends JpaRepository<SupportManagerAlertThresholdEntity, Long> {

    Optional<SupportManagerAlertThresholdEntity> findByThresholdId(String thresholdId);

    Optional<SupportManagerAlertThresholdEntity> findByScopeTypeAndScopeId(String scopeType, String scopeId);

    Optional<SupportManagerAlertThresholdEntity> findFirstByScopeTypeOrderByCreatedAtAsc(String scopeType);
}

