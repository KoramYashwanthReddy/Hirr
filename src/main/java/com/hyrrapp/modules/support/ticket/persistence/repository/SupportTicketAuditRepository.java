package com.hyrrapp.modules.support.ticket.persistence.repository;

import com.hyrrapp.modules.support.ticket.persistence.entity.SupportTicketAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SupportTicketAuditRepository extends JpaRepository<SupportTicketAuditEntity, Long> {
    @Query("select a from SupportTicketAuditEntity a where (:reference is null or lower(a.publicReference) = lower(:reference)) and (:actorUserId is null or a.actorUserId = :actorUserId) order by a.timestamp desc")
    List<SupportTicketAuditEntity> search(@Param("reference") String reference,
                                          @Param("actorUserId") Long actorUserId);
}
