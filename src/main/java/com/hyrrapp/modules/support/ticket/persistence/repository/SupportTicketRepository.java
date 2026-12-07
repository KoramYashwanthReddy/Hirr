package com.hyrrapp.modules.support.ticket.persistence.repository;

import com.hyrrapp.modules.support.ticket.persistence.entity.SupportTicketEntity;
import com.hyrrapp.modules.support.ticket.dto.RequesterTicketMetrics;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.time.Instant;
import java.util.Collection;

public interface SupportTicketRepository extends JpaRepository<SupportTicketEntity, Long>, JpaSpecificationExecutor<SupportTicketEntity> {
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
            "and (cast(:companyId as string) is null or lower(t.companyId) = lower(cast(:companyId as string)))")
    RequesterTicketMetrics aggregateRequesterTickets(@Param("requesterUserId") Long requesterUserId,
                                                       @Param("companyId") String companyId);

    @Query("select t from SupportTicketEntity t where t.requesterUserId = :requesterUserId " +
            "and (cast(:companyId as string) is null or lower(t.companyId) = lower(cast(:companyId as string))) " +
            "and (cast(:status as string) is null or upper(t.status) = upper(cast(:status as string))) " +
            "and (cast(:category as string) is null or lower(coalesce(t.categoryName, '')) like lower(concat('%', cast(:category as string), '%'))) " +
            "and (cast(:priority as string) is null or upper(t.priority) = upper(cast(:priority as string))) " +
            "and (:dateFrom is null or t.createdAt >= :dateFrom) " +
            "and (:dateTo is null or t.createdAt <= :dateTo) " +
            "and (cast(:query as string) is null or lower(t.publicReference) like lower(concat('%', cast(:query as string), '%')) " +
            "or lower(t.subject) like lower(concat('%', cast(:query as string), '%')) " +
            "or lower(t.description) like lower(concat('%', cast(:query as string), '%')) " +
            "or lower(coalesce(t.categoryName, '')) like lower(concat('%', cast(:query as string), '%'))) ")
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

    @Query("select t from SupportTicketEntity t where (cast(:companyId as string) is null or lower(t.companyId) = lower(cast(:companyId as string))) and (cast(:status as string) is null or lower(t.status) = lower(cast(:status as string))) order by t.createdAt desc, t.id desc")
    Page<SupportTicketEntity> findVisibleTickets(@Param("companyId") String companyId,
                                                 @Param("status") String status,
                                                 Pageable pageable);
}
