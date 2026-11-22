package com.hyrrapp.modules.support.sla.repository;

import com.hyrrapp.modules.support.sla.entity.SupportTicketSlaClockEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportTicketSlaClockRepository extends JpaRepository<SupportTicketSlaClockEntity, String> {
    List<SupportTicketSlaClockEntity> findAllByTicketReferenceIgnoreCaseOrderByCommitmentType(String ticketReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from SupportTicketSlaClockEntity c where c.id = :id")
    Optional<SupportTicketSlaClockEntity> findByIdForUpdate(@Param("id") String id);
}
