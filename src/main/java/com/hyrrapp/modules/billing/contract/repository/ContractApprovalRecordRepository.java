package com.hyrrapp.modules.billing.contract.repository;

import com.hyrrapp.modules.billing.contract.entity.ContractApprovalRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ContractApprovalRecordRepository extends JpaRepository<ContractApprovalRecordEntity, Long> {

    List<ContractApprovalRecordEntity> findByContractIdOrderByCreatedAtDesc(Long contractId);

    List<ContractApprovalRecordEntity> findByContractIdAndVersionIdOrderByCreatedAtDesc(Long contractId, Long versionId);
}
