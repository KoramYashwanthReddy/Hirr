package com.hyrrapp.modules.support.improvement.repository;

import com.hyrrapp.modules.support.improvement.entity.ProcessRollbackEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProcessRollbackRepository extends JpaRepository<ProcessRollbackEntity, Long> {

    Optional<ProcessRollbackEntity> findByRollbackId(String rollbackId);

    List<ProcessRollbackEntity> findByInitiative_InitiativeIdOrderByRollbackTimestampDesc(String initiativeId);
}

