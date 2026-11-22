package com.hyrrapp.modules.support.sla.deadline.repository;

import com.hyrrapp.modules.support.sla.deadline.entity.SupportTicketSlaDeadlineEntity;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import com.hyrrapp.modules.support.sla.deadline.dto.DeadlineStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportTicketSlaDeadlineRepository extends JpaRepository<SupportTicketSlaDeadlineEntity, String> {
    List<SupportTicketSlaDeadlineEntity> findAllByTicketReferenceIgnoreCaseOrderByCommitmentType(String ticketReference);
    Optional<SupportTicketSlaDeadlineEntity> findFirstByTicketReferenceIgnoreCaseAndCommitmentType(
            String ticketReference, SlaCommitmentType commitmentType);

    @Query("select d from SupportTicketSlaDeadlineEntity d " +
            "where (:status is null or d.status = :status) " +
            "and (:commitmentType is null or d.commitmentType = :commitmentType) " +
            "order by d.calculatedDeadline asc, d.id asc")
    Page<SupportTicketSlaDeadlineEntity> findFiltered(@Param("status") DeadlineStatus status,
            @Param("commitmentType") SlaCommitmentType commitmentType, Pageable pageable);

    @Query("select d from SupportTicketSlaDeadlineEntity d where (:status is null or d.status = :status) " +
            "and (:commitmentType is null or d.commitmentType = :commitmentType) " +
            "and (:tenantId is null or exists (select t.id from SupportTicketEntity t " +
            "where lower(t.publicReference) = lower(d.ticketReference) and lower(t.companyId) = lower(:tenantId))) " +
            "order by d.calculatedDeadline asc, d.id asc")
    Page<SupportTicketSlaDeadlineEntity> findFilteredForTenant(@Param("status") DeadlineStatus status,
            @Param("commitmentType") SlaCommitmentType commitmentType, @Param("tenantId") String tenantId,
            Pageable pageable);
}
