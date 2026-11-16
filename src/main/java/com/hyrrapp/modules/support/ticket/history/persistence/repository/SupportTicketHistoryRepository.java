package com.hyrrapp.modules.support.ticket.history.persistence.repository;

import com.hyrrapp.modules.support.ticket.history.persistence.entity.SupportTicketHistoryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupportTicketHistoryRepository extends JpaRepository<SupportTicketHistoryEntity, Long> {
    long countByVisibilityIgnoreCase(String visibility);

    @Query("select h from SupportTicketHistoryEntity h where upper(h.publicReference) = upper(:reference) and (:activityType is null or upper(h.activityType) = upper(:activityType)) and (:includeInternal = true or upper(h.visibility) = 'CUSTOMER_VISIBLE') order by h.createdAt desc")
    Page<SupportTicketHistoryEntity> findTicketTimeline(@Param("reference") String reference,
                                                        @Param("activityType") String activityType,
                                                        @Param("includeInternal") boolean includeInternal,
                                                        Pageable pageable);
}
