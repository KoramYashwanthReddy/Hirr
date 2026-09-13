package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.IntegrationLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IntegrationLogRepository extends JpaRepository<IntegrationLog, Long> {
    List<IntegrationLog> findTop5ByOrderByCreatedAtDesc();
    List<IntegrationLog> findAllByOrderByCreatedAtDesc();
    Page<IntegrationLog> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
