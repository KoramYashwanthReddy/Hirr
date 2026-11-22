package com.hyrrapp.modules.support.conversation.persistence.repository;

import com.hyrrapp.modules.support.conversation.persistence.entity.SupportConversationEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SupportConversationRepository extends JpaRepository<SupportConversationEntity, Long> {
    Optional<SupportConversationEntity> findByTicketReferenceIgnoreCase(String ticketReference);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from SupportConversationEntity c where upper(c.ticketReference) = upper(:ticketReference)")
    Optional<SupportConversationEntity> findByTicketReferenceForUpdate(@Param("ticketReference") String ticketReference);
}
