package com.hyrrapp.modules.support.knowledge.search.repository;

import com.hyrrapp.modules.support.knowledge.search.entity.KnowledgeSearchEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface KnowledgeSearchEventRepository extends JpaRepository<KnowledgeSearchEventEntity, Long> {
    Optional<KnowledgeSearchEventEntity> findByEventId(String eventId);
    Page<KnowledgeSearchEventEntity> findByCompanyIdOrderByCreatedAtDesc(String companyId, Pageable pageable);
    long countByContextType(String contextType);
}

