package com.hyrrapp.modules.integration.environment.repository;

import com.hyrrapp.modules.integration.environment.entity.IntegrationConfigValidationRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IntegrationConfigValidationRecordRepository extends JpaRepository<IntegrationConfigValidationRecord, Long> {

    List<IntegrationConfigValidationRecord> findByConfigIdOrderByValidatedAtDesc(Long configId);

    List<IntegrationConfigValidationRecord> findByEnvironmentIdAndInstanceIdOrderByValidatedAtDesc(Long environmentId, Long instanceId);
}
