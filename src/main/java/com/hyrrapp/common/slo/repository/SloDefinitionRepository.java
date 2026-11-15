package com.hyrrapp.common.slo.repository;

import com.hyrrapp.common.slo.entity.SloDefinitionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SloDefinitionRepository extends JpaRepository<SloDefinitionEntity, Long> {
    Optional<SloDefinitionEntity> findBySloId(String sloId);
    List<SloDefinitionEntity> findBySliId(String sliId);
    List<SloDefinitionEntity> findByApprovalStatus(String approvalStatus);
    List<SloDefinitionEntity> findByCriticality(String criticality);
    List<SloDefinitionEntity> findByStatus(String status);
    List<SloDefinitionEntity> findAllByOrderByCriticalityAscNameAsc();
}

