package com.hyrrapp.modules.support.knowledge.repository;

import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeContextMappingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportKnowledgeContextMappingRepository extends JpaRepository<SupportKnowledgeContextMappingEntity, Long> {

    Optional<SupportKnowledgeContextMappingEntity> findByMappingId(String mappingId);

    boolean existsByMappingId(String mappingId);

    List<SupportKnowledgeContextMappingEntity> findByContextIdAndActiveTrueOrderByPriorityWeightDesc(String contextId);

    List<SupportKnowledgeContextMappingEntity> findByContextIdOrderByPriorityWeightDesc(String contextId);

    List<SupportKnowledgeContextMappingEntity> findByActiveTrueOrderByPriorityWeightDesc();

    List<SupportKnowledgeContextMappingEntity> findAllByOrderByContextIdAscPriorityWeightDesc();

    List<SupportKnowledgeContextMappingEntity> findByArticleId(String articleId);

    long countByActiveTrue();
}

