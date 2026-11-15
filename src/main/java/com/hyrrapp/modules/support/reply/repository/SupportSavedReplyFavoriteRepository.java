package com.hyrrapp.modules.support.reply.repository;

import com.hyrrapp.modules.support.reply.domain.SupportSavedReplyFavoriteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportSavedReplyFavoriteRepository extends JpaRepository<SupportSavedReplyFavoriteEntity, Long> {

    List<SupportSavedReplyFavoriteEntity> findByUserId(Long userId);

    Optional<SupportSavedReplyFavoriteEntity> findByTemplateIdAndUserId(String templateId, Long userId);

    void deleteByTemplateIdAndUserId(String templateId, Long userId);

    boolean existsByTemplateIdAndUserId(String templateId, Long userId);
}

