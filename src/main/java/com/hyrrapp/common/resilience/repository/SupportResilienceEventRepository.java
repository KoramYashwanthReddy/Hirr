package com.hyrrapp.common.resilience.repository;

import com.hyrrapp.common.resilience.entity.SupportResilienceEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportResilienceEventRepository extends JpaRepository<SupportResilienceEventEntity, Long> {

    List<SupportResilienceEventEntity> findByDependencyIdOrderByCreatedAtDesc(String dependencyId);

    List<SupportResilienceEventEntity> findTop50ByOrderByCreatedAtDesc();
}

