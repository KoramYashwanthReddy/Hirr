package com.hyrrapp.modules.hiringmanager.repository;

import com.hyrrapp.modules.hiringmanager.entity.RequisitionApprovalStage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RequisitionApprovalStageRepository extends JpaRepository<RequisitionApprovalStage, Long> {

    List<RequisitionApprovalStage> findByRequisitionIdOrderByStageOrderAsc(Long requisitionId);

    Optional<RequisitionApprovalStage> findByRequisitionIdAndStageOrder(Long requisitionId, Integer stageOrder);

    List<RequisitionApprovalStage> findByCompanyIdAndStatus(Long companyId, String status);

    List<RequisitionApprovalStage> findByApproverUserIdAndStatus(Long approverUserId, String status);

    long countByRequisitionId(Long requisitionId);

    void deleteByRequisitionId(Long requisitionId);
}

