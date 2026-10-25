package com.hyrrapp.identity.repository;

import com.hyrrapp.identity.entity.IdentityAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IdentityAuditEventRepository extends JpaRepository<IdentityAuditEvent, Long> {

    List<IdentityAuditEvent> findByUserEmailOrderByCreatedAtDesc(String userEmail);
}
