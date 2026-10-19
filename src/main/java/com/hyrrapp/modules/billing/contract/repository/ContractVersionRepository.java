package com.hyrrapp.modules.billing.contract.repository;

import com.hyrrapp.modules.billing.contract.domain.ContractVersionStatus;
import com.hyrrapp.modules.billing.contract.entity.ContractVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ContractVersionRepository extends JpaRepository<ContractVersionEntity, Long> {

    List<ContractVersionEntity> findByContractIdOrderByVersionNumberDesc(Long contractId);

    Optional<ContractVersionEntity> findByContractIdAndVersionNumber(Long contractId, Integer versionNumber);

    Optional<ContractVersionEntity> findFirstByContractIdAndStatusOrderByVersionNumberDesc(
            Long contractId, ContractVersionStatus status);

    @Query("SELECT v FROM ContractVersionEntity v WHERE v.contractId = :contractId " +
           "AND v.status = 'APPROVED' " +
           "AND v.effectiveStartDate <= :evaluationTime " +
           "AND v.effectiveEndDate >= :evaluationTime " +
           "ORDER BY v.versionNumber DESC")
    List<ContractVersionEntity> findEffectiveVersions(
            @Param("contractId") Long contractId,
            @Param("evaluationTime") LocalDateTime evaluationTime);
}
