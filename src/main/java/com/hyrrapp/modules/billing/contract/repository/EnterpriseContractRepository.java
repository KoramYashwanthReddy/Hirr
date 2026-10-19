package com.hyrrapp.modules.billing.contract.repository;

import com.hyrrapp.modules.billing.contract.domain.ContractStatus;
import com.hyrrapp.modules.billing.contract.entity.EnterpriseContractEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EnterpriseContractRepository extends JpaRepository<EnterpriseContractEntity, Long> {

    Optional<EnterpriseContractEntity> findByContractNumber(String contractNumber);

    boolean existsByContractNumber(String contractNumber);

    List<EnterpriseContractEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Page<EnterpriseContractEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<EnterpriseContractEntity> findByStatus(ContractStatus status, Pageable pageable);

    Page<EnterpriseContractEntity> findByStatusIn(Collection<ContractStatus> statuses, Pageable pageable);

    Optional<EnterpriseContractEntity> findFirstByCompanyIdAndStatusInOrderByCreatedAtDesc(
            Long companyId, Collection<ContractStatus> statuses);

    @Query("SELECT c FROM EnterpriseContractEntity c WHERE c.companyId = :companyId " +
           "AND c.status = 'ACTIVE' " +
           "AND c.startDate <= :evaluationTime " +
           "AND c.endDate >= :evaluationTime " +
           "ORDER BY c.startDate DESC")
    List<EnterpriseContractEntity> findActiveEffectiveContracts(
            @Param("companyId") Long companyId,
            @Param("evaluationTime") LocalDateTime evaluationTime);

    @Query("SELECT c FROM EnterpriseContractEntity c WHERE c.companyId = :companyId " +
           "AND c.status IN ('ACTIVE', 'APPROVED', 'SCHEDULED') " +
           "AND c.startDate <= :evaluationTime " +
           "AND c.endDate >= :evaluationTime " +
           "ORDER BY c.startDate DESC")
    List<EnterpriseContractEntity> findEligibleEffectiveContracts(
            @Param("companyId") Long companyId,
            @Param("evaluationTime") LocalDateTime evaluationTime);

    @Query("SELECT c FROM EnterpriseContractEntity c WHERE c.status = 'SCHEDULED' " +
           "AND c.startDate <= :now")
    List<EnterpriseContractEntity> findScheduledReadyToActivate(@Param("now") LocalDateTime now);

    @Query("SELECT c FROM EnterpriseContractEntity c WHERE c.status = 'ACTIVE' " +
           "AND c.endDate < :now")
    List<EnterpriseContractEntity> findActiveExpired(@Param("now") LocalDateTime now);

    @Query("SELECT c FROM EnterpriseContractEntity c WHERE c.status = 'ACTIVE' " +
           "AND c.endDate >= :now AND c.endDate <= :threshold")
    List<EnterpriseContractEntity> findExpiringSoon(
            @Param("now") LocalDateTime now,
            @Param("threshold") LocalDateTime threshold);

    long countByStatus(ContractStatus status);
}
