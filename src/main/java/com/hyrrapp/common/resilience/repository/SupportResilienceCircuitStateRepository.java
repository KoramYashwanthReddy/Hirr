package com.hyrrapp.common.resilience.repository;

import com.hyrrapp.common.resilience.entity.SupportResilienceCircuitStateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportResilienceCircuitStateRepository extends JpaRepository<SupportResilienceCircuitStateEntity, Long> {

    Optional<SupportResilienceCircuitStateEntity> findByDependencyId(String dependencyId);

    List<SupportResilienceCircuitStateEntity> findByState(String state);
}

