package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.DataExportStatus;
import com.hyrrapp.modules.user.entity.UserDataExportRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserDataExportRequestRepository extends JpaRepository<UserDataExportRequest, Long> {
    List<UserDataExportRequest> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<UserDataExportRequest> findByDownloadToken(String downloadToken);
    List<UserDataExportRequest> findByStatusAndExpiresAtBefore(DataExportStatus status, LocalDateTime now);
    void deleteByUserId(Long userId);
}
