package com.hyrrapp.modules.support.sla.deadline.repository;

import com.hyrrapp.modules.support.sla.deadline.dto.BreachReason;
import com.hyrrapp.modules.support.sla.deadline.entity.SupportSlaBreachRecordEntity;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface SupportSlaBreachRecordRepository extends JpaRepository<SupportSlaBreachRecordEntity, String> {
    List<SupportSlaBreachRecordEntity> findAllByTicketReferenceIgnoreCaseOrderByCreatedAtDesc(String ticketReference);

    Optional<SupportSlaBreachRecordEntity> findFirstByTicketReferenceIgnoreCaseAndCommitmentTypeAndBreachReason(
            String ticketReference, SlaCommitmentType commitmentType, BreachReason breachReason);

    Optional<SupportSlaBreachRecordEntity> findFirstByTicketReferenceIgnoreCaseAndCommitmentTypeOrderByCreatedAtAsc(
            String ticketReference, SlaCommitmentType commitmentType);

    @Query("select b from SupportSlaBreachRecordEntity b " +
            "where (:commitmentType is null or b.commitmentType = :commitmentType) " +
            "and (:status is null or b.status = :status) " +
            "and (:ticketReference is null or lower(b.ticketReference) = lower(:ticketReference)) " +
            "and (:fromTime is null or b.breachConfirmedAt >= :fromTime) " +
            "and (:toTime is null or b.breachConfirmedAt <= :toTime) " +
            "order by b.breachConfirmedAt desc, b.id desc")
    Page<SupportSlaBreachRecordEntity> findFiltered(@Param("commitmentType") SlaCommitmentType commitmentType,
            @Param("status") BreachStatus status, @Param("ticketReference") String ticketReference,
            @Param("fromTime") java.time.Instant fromTime, @Param("toTime") java.time.Instant toTime,
            Pageable pageable);

    @Query("select b from SupportSlaBreachRecordEntity b where (:commitmentType is null or b.commitmentType = :commitmentType) " +
            "and (:status is null or b.status = :status) " +
            "and (:ticketReference is null or lower(b.ticketReference) = lower(:ticketReference)) " +
            "and (:fromTime is null or b.breachConfirmedAt >= :fromTime) " +
            "and (:toTime is null or b.breachConfirmedAt <= :toTime) " +
            "and (:tenantId is null or exists (select t.id from SupportTicketEntity t " +
            "where lower(t.publicReference) = lower(b.ticketReference) and lower(t.companyId) = lower(:tenantId))) " +
            "order by b.breachConfirmedAt desc, b.id desc")
    Page<SupportSlaBreachRecordEntity> findFilteredForTenant(@Param("commitmentType") SlaCommitmentType commitmentType,
            @Param("status") BreachStatus status, @Param("ticketReference") String ticketReference,
            @Param("fromTime") java.time.Instant fromTime, @Param("toTime") java.time.Instant toTime,
            @Param("tenantId") String tenantId, Pageable pageable);
}
