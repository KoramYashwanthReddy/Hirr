package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.PlatformResetRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlatformResetRequestRepository extends JpaRepository<PlatformResetRequest, Long> {
    Optional<PlatformResetRequest> findByRequestRef(String requestRef);
    Page<PlatformResetRequest> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
