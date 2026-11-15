package com.hyrrapp.common.loadrecovery.repository;

import com.hyrrapp.common.loadrecovery.entity.SupportLoadExperimentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportLoadExperimentRepository extends JpaRepository<SupportLoadExperimentEntity, Long> {
    Optional<SupportLoadExperimentEntity> findByExperimentId(String experimentId);
    List<SupportLoadExperimentEntity> findAllByOrderByStartedAtDesc();
    long countByStatus(String status);
    long countByExperimentType(String experimentType);
}

