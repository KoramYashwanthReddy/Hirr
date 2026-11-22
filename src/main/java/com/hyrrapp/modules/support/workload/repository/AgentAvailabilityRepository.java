package com.hyrrapp.modules.support.workload.repository;

import com.hyrrapp.modules.support.workload.entity.AgentAvailabilityEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentAvailabilityRepository extends JpaRepository<AgentAvailabilityEntity, Long> {
    List<AgentAvailabilityEntity> findAllByOrderByDisplayNameAscAgentUserIdAsc();
}
