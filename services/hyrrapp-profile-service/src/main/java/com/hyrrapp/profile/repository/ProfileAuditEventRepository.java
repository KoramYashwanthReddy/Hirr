package com.hyrrapp.profile.repository;

import com.hyrrapp.profile.entity.ProfileAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProfileAuditEventRepository extends JpaRepository<ProfileAuditEvent, Long> {
    List<ProfileAuditEvent> findByUserIdOrderByTimestampDesc(Long userId);
}
