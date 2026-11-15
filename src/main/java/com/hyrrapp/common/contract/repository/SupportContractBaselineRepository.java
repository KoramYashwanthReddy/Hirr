package com.hyrrapp.common.contract.repository;

import com.hyrrapp.common.contract.entity.SupportContractBaselineEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportContractBaselineRepository extends JpaRepository<SupportContractBaselineEntity, Long> {

    Optional<SupportContractBaselineEntity> findByBaselineId(String baselineId);

    Optional<SupportContractBaselineEntity> findByContractIdAndIsActiveTrue(String contractId);

    List<SupportContractBaselineEntity> findByContractIdOrderByApprovedAtDesc(String contractId);

    List<SupportContractBaselineEntity> findByIsActiveTrue();
}

