package com.hyrrapp.modules.support.incident.impact.repository;

import com.hyrrapp.modules.support.incident.impact.entity.IncidentResponseDependencyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentResponseDependencyRepository extends JpaRepository<IncidentResponseDependencyEntity, Long> {

    List<IncidentResponseDependencyEntity> findByRequestId(Long requestId);

    List<IncidentResponseDependencyEntity> findByDependsOnRequestId(Long dependsOnRequestId);

    Optional<IncidentResponseDependencyEntity> findByRequestIdAndDependsOnRequestId(Long requestId, Long dependsOnRequestId);

    boolean existsByRequestIdAndDependsOnRequestId(Long requestId, Long dependsOnRequestId);
}

