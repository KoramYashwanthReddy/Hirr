package com.hyrrapp.modules.support.verification.repository;

import com.hyrrapp.modules.support.verification.entity.VerificationRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VerificationRunRepository extends JpaRepository<VerificationRunEntity, Long> {
    List<VerificationRunEntity> findTop20ByOrderByStartedAtDesc();
}
