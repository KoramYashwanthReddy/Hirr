package com.hyrrapp.modules.superadmin.operations.repository;

import com.hyrrapp.modules.superadmin.operations.entity.AdminIncidentTimelineEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AdminIncidentTimelineRepository extends JpaRepository<AdminIncidentTimelineEntity, Long> {

    List<AdminIncidentTimelineEntity> findByIncidentIdOrderByCreatedAtAsc(String incidentId);
}

