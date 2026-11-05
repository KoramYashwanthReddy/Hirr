package com.hyrrapp.modules.automation.repository;

import com.hyrrapp.modules.automation.entity.WorkflowKillSwitchEntity;
import com.hyrrapp.modules.automation.enums.EmergencyControlType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WorkflowKillSwitchRepository extends JpaRepository<WorkflowKillSwitchEntity, Long> {

    Optional<WorkflowKillSwitchEntity> findByControlTypeAndTargetIdentifier(
            EmergencyControlType controlType,
            String targetIdentifier
    );

    List<WorkflowKillSwitchEntity> findByActiveTrue();
}

