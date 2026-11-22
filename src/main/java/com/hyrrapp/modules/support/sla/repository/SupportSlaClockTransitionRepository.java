package com.hyrrapp.modules.support.sla.repository;

import com.hyrrapp.modules.support.sla.entity.SupportSlaClockTransitionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportSlaClockTransitionRepository extends JpaRepository<SupportSlaClockTransitionEntity, String> {
    List<SupportSlaClockTransitionEntity> findAllByClockIdOrderByTransitionedAtAsc(String clockId);
}
