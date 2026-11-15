package com.hyrrapp.modules.support.technical.reproduction.repository;

import com.hyrrapp.modules.support.technical.reproduction.entity.SupportEngineeringHandoffClarificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportEngineeringHandoffClarificationRepository extends JpaRepository<SupportEngineeringHandoffClarificationEntity, Long> {

    Optional<SupportEngineeringHandoffClarificationEntity> findByClarificationId(String clarificationId);

    List<SupportEngineeringHandoffClarificationEntity> findByHandoffIdOrderByRequestedAtAsc(String handoffId);

    long countByHandoffIdAndStatus(String handoffId, String status);
}

