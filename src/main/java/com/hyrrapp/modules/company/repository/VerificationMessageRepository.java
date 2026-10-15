package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationMessageRepository extends JpaRepository<VerificationMessage, Long> {

    Page<VerificationMessage> findByConversationIdAndIsInternalOnlyFalseOrderByCreatedAtAsc(Long conversationId, Pageable pageable);

    Page<VerificationMessage> findByConversationIdOrderByCreatedAtAsc(Long conversationId, Pageable pageable);

    List<VerificationMessage> findTop10ByConversationCompanyIdAndIsInternalOnlyFalseOrderByCreatedAtDesc(Long companyId);

    Optional<VerificationMessage> findTopByConversationIdAndIsInternalOnlyFalseOrderByCreatedAtDesc(Long conversationId);

    Optional<VerificationMessage> findTopByConversationIdOrderByCreatedAtDesc(Long conversationId);

    @Query("SELECT COUNT(m) FROM VerificationMessage m " +
            "WHERE m.conversation.id = :conversationId " +
            "AND m.isInternalOnly = false " +
            "AND m.senderUser.id <> :userId " +
            "AND (:lastReadId IS NULL OR m.id > :lastReadId)")
    long countUnreadForUserInConversation(
            @Param("conversationId") Long conversationId,
            @Param("userId") Long userId,
            @Param("lastReadId") Long lastReadId
    );

    @Query("SELECT COUNT(m) FROM VerificationMessage m " +
            "WHERE m.conversation.company.id = :companyId " +
            "AND m.conversation.status = 'ACTIVE' " +
            "AND m.isInternalOnly = false " +
            "AND m.senderUser.id <> :userId " +
            "AND m.id > COALESCE(" +
            "   (SELECT rs.lastReadMessageId FROM VerificationMessageReadState rs " +
            "    WHERE rs.conversation.id = m.conversation.id AND rs.user.id = :userId), 0L)")
    long countTotalUnreadForUserInCompany(
            @Param("companyId") Long companyId,
            @Param("userId") Long userId
    );

    @Query("SELECT COUNT(DISTINCT m.conversation.id) FROM VerificationMessage m " +
            "WHERE m.conversation.company.id = :companyId " +
            "AND m.conversation.status = 'ACTIVE' " +
            "AND m.isInternalOnly = false " +
            "AND m.senderUser.id <> :userId " +
            "AND m.id > COALESCE(" +
            "   (SELECT rs.lastReadMessageId FROM VerificationMessageReadState rs " +
            "    WHERE rs.conversation.id = m.conversation.id AND rs.user.id = :userId), 0L)")
    long countUnreadConversationsForUserInCompany(
            @Param("companyId") Long companyId,
            @Param("userId") Long userId
    );
}
