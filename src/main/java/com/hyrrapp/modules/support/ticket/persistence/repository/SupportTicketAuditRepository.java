package com.hyrrapp.modules.support.ticket.persistence.repository;

import com.hyrrapp.modules.support.ticket.persistence.entity.SupportTicketAuditEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupportTicketAuditRepository extends JpaRepository<SupportTicketAuditEntity, Long> {
    @Query(value = "select a from SupportTicketAuditEntity a where (:reference is null or lower(a.publicReference) = lower(:reference)) " +
            "and (:actorUserId is null or a.actorUserId = :actorUserId) order by a.timestamp desc, a.id desc",
            countQuery = "select count(a) from SupportTicketAuditEntity a where (:reference is null or lower(a.publicReference) = lower(:reference)) " +
                    "and (:actorUserId is null or a.actorUserId = :actorUserId)")
    Page<SupportTicketAuditEntity> search(@Param("reference") String reference,
                                          @Param("actorUserId") Long actorUserId, Pageable pageable);

    @Query(value = "select a from SupportTicketAuditEntity a where (:reference is null or lower(a.publicReference) = lower(:reference)) " +
            "and (:actorUserId is null or a.actorUserId = :actorUserId) " +
            "and (:tenantId is null or exists (select t.id from SupportTicketEntity t " +
            "where lower(t.publicReference) = lower(a.publicReference) and lower(t.companyId) = lower(:tenantId))) " +
            "order by a.timestamp desc, a.id desc",
            countQuery = "select count(a) from SupportTicketAuditEntity a where (:reference is null or lower(a.publicReference) = lower(:reference)) " +
                    "and (:actorUserId is null or a.actorUserId = :actorUserId) " +
                    "and (:tenantId is null or exists (select t.id from SupportTicketEntity t " +
                    "where lower(t.publicReference) = lower(a.publicReference) and lower(t.companyId) = lower(:tenantId)))")
    Page<SupportTicketAuditEntity> searchForTenant(@Param("reference") String reference,
            @Param("actorUserId") Long actorUserId, @Param("tenantId") String tenantId, Pageable pageable);
}
