package com.hyrrapp.modules.support.ticket.persistence.repository;

import com.hyrrapp.modules.support.ticket.persistence.entity.SupportTicketEntity;
import com.hyrrapp.modules.support.ticket.dto.RequesterTicketMetrics;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.time.Instant;
import java.util.Collection;

public interface SupportTicketRepository extends JpaRepository<SupportTicketEntity, Long> {
    @Query("select count(t) from SupportTicketEntity t where t.assignedAgentId = :agentId and upper(t.status) in :statuses")
    long countActiveByAssignedAgentId(@Param("agentId") Long agentId, @Param("statuses") Collection<String> statuses);
    long countByStatusIgnoreCase(String status);
    long countByCompanyIdIsNull();
    Optional<SupportTicketEntity> findByPublicReferenceIgnoreCase(String publicReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from SupportTicketEntity t where upper(t.publicReference) = upper(:reference)")
    Optional<SupportTicketEntity> findByPublicReferenceForUpdate(@Param("reference") String reference);

    boolean existsByPublicReferenceIgnoreCase(String publicReference);
    List<SupportTicketEntity> findAllByOrderByCreatedAtDesc();
    Page<SupportTicketEntity> findByRequesterUserIdOrderByCreatedAtDescIdDesc(Long requesterUserId, Pageable pageable);
    Page<SupportTicketEntity> findByRequesterUserIdAndStatusIgnoreCaseOrderByCreatedAtDescIdDesc(Long requesterUserId, String status, Pageable pageable);
    @Query("select distinct t.companyId from SupportTicketEntity t where t.requesterUserId = :requesterUserId " +
            "and t.companyId is not null order by t.companyId asc")
    List<String> findRequesterCompanyIds(@Param("requesterUserId") Long requesterUserId);

    @Query("select new com.hyrrapp.modules.support.ticket.dto.RequesterTicketMetrics(" +
            "count(t), " +
            "coalesce(sum(case when upper(t.status) = 'OPEN' or (upper(t.status) not in ('IN_PROGRESS', 'WAITING_FOR_SUPPORT', 'WAITING_FOR_CUSTOMER', 'RESOLVED', 'CLOSED') and upper(t.status) not like '%WAITING%' and upper(t.status) not like '%PROGRESS%') then 1 else 0 end), 0), " +
            "coalesce(sum(case when upper(t.status) in ('IN_PROGRESS', 'WAITING_FOR_SUPPORT') or upper(t.status) like '%PROGRESS%' then 1 else 0 end), 0), " +
            "coalesce(sum(case when upper(t.status) = 'WAITING_FOR_CUSTOMER' or (upper(t.status) like '%WAITING%' and upper(t.status) <> 'WAITING_FOR_SUPPORT') then 1 else 0 end), 0), " +
            "coalesce(sum(case when upper(t.status) = 'RESOLVED' then 1 else 0 end), 0), " +
            "coalesce(sum(case when upper(t.status) = 'CLOSED' then 1 else 0 end), 0)) " +
            "from SupportTicketEntity t where t.requesterUserId = :requesterUserId " +
            "and (:companyId is null or lower(t.companyId) = lower(:companyId))")
    RequesterTicketMetrics aggregateRequesterTickets(@Param("requesterUserId") Long requesterUserId,
                                                       @Param("companyId") String companyId);

    @Query("select t from SupportTicketEntity t where t.requesterUserId = :requesterUserId " +
            "and (:companyId is null or lower(t.companyId) = lower(:companyId)) " +
            "and (:status is null or upper(t.status) = upper(:status)) " +
            "and (:category is null or lower(coalesce(t.categoryName, '')) like lower(concat('%', :category, '%'))) " +
            "and (:priority is null or upper(t.priority) = upper(:priority)) " +
            "and (:dateFrom is null or t.createdAt >= :dateFrom) " +
            "and (:dateTo is null or t.createdAt <= :dateTo) " +
            "and (:query is null or lower(t.publicReference) like lower(concat('%', :query, '%')) " +
            "or lower(t.subject) like lower(concat('%', :query, '%')) " +
            "or lower(t.description) like lower(concat('%', :query, '%')) " +
            "or lower(coalesce(t.categoryName, '')) like lower(concat('%', :query, '%'))) ")
    Page<SupportTicketEntity> searchRequesterTickets(@Param("requesterUserId") Long requesterUserId,
                                                     @Param("companyId") String companyId,
                                                     @Param("status") String status,
                                                     @Param("category") String category,
                                                     @Param("priority") String priority,
                                                     @Param("dateFrom") Instant dateFrom,
                                                     @Param("dateTo") Instant dateTo,
                                                     @Param("query") String query,
                                                     Pageable pageable);
    Page<SupportTicketEntity> findByCompanyIdIgnoreCaseOrderByCreatedAtDescIdDesc(String companyId, Pageable pageable);
    Page<SupportTicketEntity> findByCompanyIdIgnoreCaseAndStatusIgnoreCaseOrderByCreatedAtDescIdDesc(String companyId, String status, Pageable pageable);

    @Query("select t from SupportTicketEntity t where (:companyId is null or lower(t.companyId) = lower(:companyId)) and (:status is null or lower(t.status) = lower(:status)) order by t.createdAt desc, t.id desc")
    Page<SupportTicketEntity> findVisibleTickets(@Param("companyId") String companyId,
                                                 @Param("status") String status,
                                                 Pageable pageable);
}
