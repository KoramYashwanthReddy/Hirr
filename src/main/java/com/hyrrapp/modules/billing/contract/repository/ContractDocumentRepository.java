package com.hyrrapp.modules.billing.contract.repository;

import com.hyrrapp.modules.billing.contract.entity.ContractDocumentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ContractDocumentRepository extends JpaRepository<ContractDocumentEntity, Long> {

    List<ContractDocumentEntity> findByContractIdOrderByCreatedAtDesc(Long contractId);
}
