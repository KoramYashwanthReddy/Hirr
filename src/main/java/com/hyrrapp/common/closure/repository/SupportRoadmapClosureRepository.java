package com.hyrrapp.common.closure.repository;

import com.hyrrapp.common.closure.entity.SupportRoadmapClosureEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SupportRoadmapClosureRepository extends JpaRepository<SupportRoadmapClosureEntity, String> {
    Optional<SupportRoadmapClosureEntity> findByFrozenStatus(String frozenStatus);
}

