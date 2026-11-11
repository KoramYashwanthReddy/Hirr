package com.hyrrapp.modules.duplicate.repository;

import com.hyrrapp.modules.duplicate.entity.DuplicateFindingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DuplicateFindingRepository extends JpaRepository<DuplicateFindingEntity, Long> {

    List<DuplicateFindingEntity> findByCaseId(Long caseId);

    List<DuplicateFindingEntity> findByMatchId(Long matchId);

    List<DuplicateFindingEntity> findByReasonCode(String reasonCode);
}

