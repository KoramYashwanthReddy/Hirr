package com.hyrrapp.common.contract.repository;

import com.hyrrapp.common.contract.entity.SupportApiContractEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportApiContractRepository extends JpaRepository<SupportApiContractEntity, Long> {

    Optional<SupportApiContractEntity> findByContractId(String contractId);

    List<SupportApiContractEntity> findByStatus(String status);

    List<SupportApiContractEntity> findByProviderService(String providerService);

    boolean existsByContractId(String contractId);
}

