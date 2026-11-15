package com.hyrrapp.common.contract.repository;

import com.hyrrapp.common.contract.entity.SupportEventContractEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportEventContractRepository extends JpaRepository<SupportEventContractEntity, Long> {

    Optional<SupportEventContractEntity> findByContractId(String contractId);

    Optional<SupportEventContractEntity> findByEventType(String eventType);

    List<SupportEventContractEntity> findByStatus(String status);

    boolean existsByContractId(String contractId);
}

