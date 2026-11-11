package com.hyrrapp.modules.fraudgovernance.repository;

import com.hyrrapp.modules.fraudgovernance.entity.FraudThresholdCalibrationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudThresholdCalibrationRepository extends JpaRepository<FraudThresholdCalibrationEntity, Long> {

    Optional<FraudThresholdCalibrationEntity> findByCalibrationReference(String calibrationReference);

    List<FraudThresholdCalibrationEntity> findByRuleDefinitionIdOrderByCreatedAtDesc(Long ruleId);

    Page<FraudThresholdCalibrationEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}

