package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.repository;

import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.entity.PrivilegedActionDecisionHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PrivilegedActionDecisionHistoryRepository extends JpaRepository<PrivilegedActionDecisionHistoryEntity, Long> {

    List<PrivilegedActionDecisionHistoryEntity> findByApprovalRequestIdOrderByOccurredAtAsc(Long approvalRequestId);

    List<PrivilegedActionDecisionHistoryEntity> findByRequestReferenceOrderByOccurredAtAsc(String requestReference);
}

