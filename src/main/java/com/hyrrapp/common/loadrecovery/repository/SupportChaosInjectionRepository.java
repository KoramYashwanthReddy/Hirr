package com.hyrrapp.common.loadrecovery.repository;

import com.hyrrapp.common.loadrecovery.entity.SupportChaosInjectionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportChaosInjectionRepository extends JpaRepository<SupportChaosInjectionEntity, Long> {
    Optional<SupportChaosInjectionEntity> findByInjectionId(String injectionId);
    List<SupportChaosInjectionEntity> findByExperimentIdOrderByInjectedAtAsc(String experimentId);
    List<SupportChaosInjectionEntity> findAllByOrderByInjectedAtDesc();
    long countByStatus(String status);
}

