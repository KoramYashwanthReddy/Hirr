package com.hyrrapp.modules.billing.contract.repository;

import com.hyrrapp.modules.billing.contract.entity.ContractHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ContractHistoryRepository extends JpaRepository<ContractHistoryEntity, Long> {

    List<ContractHistoryEntity> findByContractIdOrderByCreatedAtDesc(Long contractId);
}
