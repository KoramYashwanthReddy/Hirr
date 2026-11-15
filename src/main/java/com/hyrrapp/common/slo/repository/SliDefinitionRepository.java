package com.hyrrapp.common.slo.repository;

import com.hyrrapp.common.slo.entity.SliDefinitionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SliDefinitionRepository extends JpaRepository<SliDefinitionEntity, Long> {
    Optional<SliDefinitionEntity> findBySliId(String sliId);
    List<SliDefinitionEntity> findByIsActiveTrue();
    List<SliDefinitionEntity> findByWorkflow(String workflow);
    List<SliDefinitionEntity> findByMeasurementType(String measurementType);
}

