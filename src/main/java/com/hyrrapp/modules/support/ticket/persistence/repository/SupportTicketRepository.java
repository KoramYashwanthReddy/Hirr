package com.hyrrapp.modules.support.ticket.persistence.repository;

import com.hyrrapp.modules.support.ticket.persistence.entity.SupportTicketEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SupportTicketRepository extends JpaRepository<SupportTicketEntity, Long> {
    long countByStatusIgnoreCase(String status);
    long countByCompanyIdIsNull();
    Optional<SupportTicketEntity> findByPublicReferenceIgnoreCase(String publicReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from SupportTicketEntity t where upper(t.publicReference) = upper(:reference)")
    Optional<SupportTicketEntity> findByPublicReferenceForUpdate(@Param("reference") String reference);

    boolean existsByPublicReferenceIgnoreCase(String publicReference);
    List<SupportTicketEntity> findAllByOrderByCreatedAtDesc();
    Page<SupportTicketEntity> findByRequesterUserIdOrderByCreatedAtDesc(Long requesterUserId, Pageable pageable);
    Page<SupportTicketEntity> findByRequesterUserIdAndStatusIgnoreCaseOrderByCreatedAtDesc(Long requesterUserId, String status, Pageable pageable);
    Page<SupportTicketEntity> findByCompanyIdIgnoreCaseOrderByCreatedAtDesc(String companyId, Pageable pageable);
    Page<SupportTicketEntity> findByCompanyIdIgnoreCaseAndStatusIgnoreCaseOrderByCreatedAtDesc(String companyId, String status, Pageable pageable);

    @Query("select t from SupportTicketEntity t where (:companyId is null or lower(t.companyId) = lower(:companyId)) and (:status is null or lower(t.status) = lower(:status)) order by t.createdAt desc")
    Page<SupportTicketEntity> findVisibleTickets(@Param("companyId") String companyId,
                                                 @Param("status") String status,
                                                 Pageable pageable);
}
