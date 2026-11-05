package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.EmailStudioAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EmailStudioAuditEventRepository extends JpaRepository<EmailStudioAuditEvent, Long> {

    List<EmailStudioAuditEvent> findByTemplateKeyAndLocaleOrderByCreatedAtDesc(String templateKey, String locale);

    List<EmailStudioAuditEvent> findTop50ByOrderByCreatedAtDesc();
}

