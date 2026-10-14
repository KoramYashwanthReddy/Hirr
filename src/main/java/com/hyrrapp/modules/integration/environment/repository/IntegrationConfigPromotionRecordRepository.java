package com.hyrrapp.modules.integration.environment.repository;

import com.hyrrapp.modules.integration.environment.entity.IntegrationConfigPromotionRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IntegrationConfigPromotionRecordRepository extends JpaRepository<IntegrationConfigPromotionRecord, Long> {

    List<IntegrationConfigPromotionRecord> findByInstanceIdOrderByCreatedAtDesc(Long instanceId);

    @Query("SELECT p FROM IntegrationConfigPromotionRecord p WHERE p.sourceEnvId = :envId OR p.targetEnvId = :envId ORDER BY p.createdAt DESC")
    List<IntegrationConfigPromotionRecord> findByEnvId(@Param("envId") Long envId);

    Page<IntegrationConfigPromotionRecord> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
