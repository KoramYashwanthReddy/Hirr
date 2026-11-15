package com.hyrrapp.modules.support.improvement.repository;

import com.hyrrapp.modules.support.improvement.entity.ProcessApprovalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProcessApprovalRepository extends JpaRepository<ProcessApprovalEntity, Long> {

    Optional<ProcessApprovalEntity> findByApprovalId(String approvalId);

    List<ProcessApprovalEntity> findByInitiative_InitiativeIdOrderByDecidedAtDesc(String initiativeId);
}

