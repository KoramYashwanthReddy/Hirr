package com.hyrrapp.modules.support.reply.repository;

import com.hyrrapp.modules.support.reply.domain.SupportSavedReplyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportSavedReplyRepository extends JpaRepository<SupportSavedReplyEntity, Long> {

    Optional<SupportSavedReplyEntity> findByTemplateId(String templateId);

    List<SupportSavedReplyEntity> findByStatus(String status);

    @Query("SELECT r FROM SupportSavedReplyEntity r WHERE r.status = 'ACTIVE' " +
           "AND (r.visibilityScope = 'GLOBAL' " +
           "OR (r.visibilityScope = 'COMPANY' AND r.companyId = :companyId) " +
           "OR (r.visibilityScope = 'TEAM' AND r.teamId = :teamId) " +
           "OR (r.visibilityScope = 'PERSONAL' AND r.creatorUserId = :userId))")
    List<SupportSavedReplyEntity> findAccessibleTemplates(
            @Param("userId") Long userId,
            @Param("companyId") String companyId,
            @Param("teamId") String teamId
    );
}

