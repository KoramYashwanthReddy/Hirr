package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportBillingCaseEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportBillingCaseRepository extends JpaRepository<SupportBillingCaseEntity, Long>, JpaSpecificationExecutor<SupportBillingCaseEntity> {

    Optional<SupportBillingCaseEntity> findByCaseId(String caseId);

    Optional<SupportBillingCaseEntity> findByCaseReference(String caseReference);

    List<SupportBillingCaseEntity> findByTicketReference(String ticketReference);

    List<SupportBillingCaseEntity> findByUserId(Long userId);

    List<SupportBillingCaseEntity> findByCompanyId(Long companyId);

    List<SupportBillingCaseEntity> findBySubscriptionId(Long subscriptionId);

    List<SupportBillingCaseEntity> findByTransactionId(Long transactionId);

    List<SupportBillingCaseEntity> findByStatus(String status);

    List<SupportBillingCaseEntity> findByCategory(String category);

    List<SupportBillingCaseEntity> findByAssignedSpecialistId(String assignedSpecialistId);

    long countByStatus(String status);

    long countByCategory(String category);

    @Query("SELECT COUNT(c) FROM SupportBillingCaseEntity c WHERE c.assignedSpecialistId IS NULL OR c.assignedSpecialistId = ''")
    long countUnassigned();

    @Query("SELECT c.category, COUNT(c) FROM SupportBillingCaseEntity c GROUP BY c.category")
    List<Object[]> countGroupedByCategory();

    @Query("SELECT c.status, COUNT(c) FROM SupportBillingCaseEntity c GROUP BY c.status")
    List<Object[]> countGroupedByStatus();
}

