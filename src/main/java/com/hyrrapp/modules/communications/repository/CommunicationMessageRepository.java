package com.hyrrapp.modules.communications.repository;

import com.hyrrapp.modules.communications.entity.CommunicationMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommunicationMessageRepository extends JpaRepository<CommunicationMessage, Long> {
    List<CommunicationMessage> findAllByOrderByIdDesc();
    List<CommunicationMessage> findByTypeIgnoreCaseOrderByIdDesc(String type);
    List<CommunicationMessage> findByUnreadOrderByIdDesc(Boolean unread);
    
    long countByUnread(Boolean unread);
    long countByTypeIgnoreCase(String type);

    @Query("SELECT c FROM CommunicationMessage c WHERE " +
           "(:type = 'all' OR LOWER(c.type) = LOWER(:type)) AND " +
           "(:status = 'all' OR (:status = 'unread' AND c.unread = true) OR (:status = 'read' AND c.unread = false)) AND " +
           "(:query IS NULL OR :query = '' OR LOWER(c.sender) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.snippet) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.email) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY c.id DESC")
    List<CommunicationMessage> searchMessages(@Param("type") String type, 
                                              @Param("status") String status, 
                                              @Param("query") String query);

    List<CommunicationMessage> findAllByIdIn(List<Long> ids);
}
